package com.elgonady.lamha;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** معرض لمحة: عرض، مفضلة، مشاركة، حذف — كله من صور الجهاز بدون أي شبكة. */
public class GalleryActivity extends AppCompatActivity {

    private GridView grid;
    private TextView empty;
    private TextView btnFavFilter;
    private TextView viewerClose;
    private TextView btnShare;
    private TextView btnFavorite;
    private TextView btnDelete;
    private FrameLayout viewer;
    private ImageView viewerImage;

    private Prefs prefs;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final List<MediaStoreHelper.Shot> shots = new ArrayList<>();
    private MediaStoreHelper.Shot current;
    private boolean favoritesOnly = false;
    private ShotAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_gallery);

        prefs = new Prefs(this);
        grid = findViewById(R.id.grid);
        empty = findViewById(R.id.empty);
        btnFavFilter = findViewById(R.id.btnFavFilter);
        viewerClose = findViewById(R.id.viewerClose);
        btnShare = findViewById(R.id.btnShare);
        btnFavorite = findViewById(R.id.btnFavorite);
        btnDelete = findViewById(R.id.btnDelete);
        viewer = findViewById(R.id.viewer);
        viewerImage = findViewById(R.id.viewerImage);
        TextView btnClose = findViewById(R.id.btnClose);

        adapter = new ShotAdapter();
        grid.setAdapter(adapter);

        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        btnFavFilter.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                favoritesOnly = !favoritesOnly;
                btnFavFilter.setSelected(favoritesOnly);
                loadShots();
            }
        });

        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < shots.size()) {
                    openViewer(shots.get(position));
                }
            }
        });

        viewerClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeViewer();
            }
        });

        btnShare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (current != null) {
                    startActivity(MediaStoreHelper.shareIntent(current.uri));
                }
            }
        });

        btnFavorite.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (current == null) {
                    return;
                }
                prefs.toggleFavorite(String.valueOf(current.id));
                updateFavoriteButton();
                loadShots();
            }
        });

        btnDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDelete();
            }
        });

        loadShots();
    }

    private void loadShots() {
        io.execute(new Runnable() {
            @Override
            public void run() {
                final List<MediaStoreHelper.Shot> all = MediaStoreHelper.queryAlbum(GalleryActivity.this);
                final List<MediaStoreHelper.Shot> filtered = new ArrayList<>();
                for (MediaStoreHelper.Shot shot : all) {
                    if (!favoritesOnly || prefs.isFavorite(String.valueOf(shot.id))) {
                        filtered.add(shot);
                    }
                }
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        shots.clear();
                        shots.addAll(filtered);
                        adapter.notifyDataSetChanged();
                        empty.setVisibility(shots.isEmpty() ? View.VISIBLE : View.GONE);
                        grid.setVisibility(shots.isEmpty() ? View.GONE : View.VISIBLE);
                    }
                });
            }
        });
    }

    private void openViewer(final MediaStoreHelper.Shot shot) {
        current = shot;
        updateFavoriteButton();
        viewer.setVisibility(View.VISIBLE);
        viewerImage.setImageBitmap(null);
        io.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap bitmap = MediaStoreHelper.decode(GalleryActivity.this, shot.uri, 1800);
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (bitmap != null && current != null && current.id == shot.id) {
                            viewerImage.setImageBitmap(bitmap);
                        }
                    }
                });
            }
        });
    }

    private void closeViewer() {
        viewer.setVisibility(View.GONE);
        viewerImage.setImageBitmap(null);
        current = null;
        loadShots();
    }

    private void updateFavoriteButton() {
        if (current == null) {
            return;
        }
        boolean fav = prefs.isFavorite(String.valueOf(current.id));
        btnFavorite.setSelected(fav);
        btnFavorite.setText(fav ? "★ مفضلة" : "☆ مفضلة");
    }

    private void confirmDelete() {
        if (current == null) {
            return;
        }
        new AlertDialog.Builder(this)
                .setMessage("تحذف الصورة دي من الجهاز؟")
                .setPositiveButton("حذف", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        final MediaStoreHelper.Shot shot = current;
                        io.execute(new Runnable() {
                            @Override
                            public void run() {
                                final boolean ok = MediaStoreHelper.delete(GalleryActivity.this, shot.uri);
                                handler.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        Toast.makeText(GalleryActivity.this,
                                                ok ? getString(R.string.deleted) : "مش قادر أحذف",
                                                Toast.LENGTH_SHORT).show();
                                        closeViewer();
                                    }
                                });
                            }
                        });
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private class ShotAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return shots.size();
        }

        @Override
        public Object getItem(int position) {
            return shots.get(position);
        }

        @Override
        public long getItemId(int position) {
            return shots.get(position).id;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView;
            if (view == null) {
                view = getLayoutInflater().inflate(R.layout.item_shot, parent, false);
            }
            final ImageView image = view.findViewById(R.id.itemImage);
            TextView star = view.findViewById(R.id.itemStar);
            final MediaStoreHelper.Shot shot = shots.get(position);

            final String tag = shot.uri.toString();
            image.setTag(tag);
            image.setImageBitmap(null);
            star.setVisibility(prefs.isFavorite(String.valueOf(shot.id)) ? View.VISIBLE : View.GONE);

            io.execute(new Runnable() {
                @Override
                public void run() {
                    final Bitmap bitmap = MediaStoreHelper.decode(GalleryActivity.this, shot.uri, 320);
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (bitmap != null && tag.equals(image.getTag())) {
                                image.setImageBitmap(bitmap);
                            }
                        }
                    });
                }
            });
            return view;
        }
    }
}
