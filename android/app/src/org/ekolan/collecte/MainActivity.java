package org.ekolan.collecte;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.List;

/** Écran d'accueil : accès à la collecte, à la liste, à la carte et aux exports. */
public class MainActivity extends Activity {

    private static final int REQ_GEOJSON = 101;
    private static final int REQ_CSV = 102;

    private String pendingContent;
    private TextView stats;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout root = Ui.screen(this);
        root.addView(header());

        stats = Ui.body(this, "");
        LinearLayout statsCard = Ui.card(this);
        statsCard.addView(Ui.label(this, "État de la collecte"));
        stats.setLayoutParams(Ui.block(this, 6));
        statsCard.addView(stats);
        root.addView(statsCard, Ui.block(this, 12));

        Button newPoint = Ui.button(this, "➕   Nouveau point", Ui.PRIMARY);
        newPoint.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, CaptureActivity.class));
            }
        });
        root.addView(newPoint, Ui.block(this, 14));

        Button list = Ui.ghostButton(this, "📋   Points collectés");
        list.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, PointListActivity.class));
            }
        });
        root.addView(list, Ui.block(this, 8));

        Button map = Ui.ghostButton(this, "🗺   Carte des points");
        map.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, MapActivity.class));
            }
        });
        root.addView(map, Ui.block(this, 8));

        Button form = Ui.ghostButton(this, "⚙   Modèle de formulaire");
        form.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, FormEditorActivity.class));
            }
        });
        root.addView(form, Ui.block(this, 8));

        LinearLayout exportCard = Ui.card(this);
        exportCard.addView(Ui.label(this, "Exporter les données"));
        TextView hint = Ui.muted(this, "GeoJSON : à ouvrir dans QGIS, sur la carte EKOLAN "
                + "ou dans n'importe quel SIG. CSV : tableur.");
        hint.setLayoutParams(Ui.block(this, 6));
        exportCard.addView(hint);

        Button expGeo = Ui.button(this, "⬇   Exporter en GeoJSON", Ui.ACCENT);
        expGeo.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                export(true);
            }
        });
        exportCard.addView(expGeo, Ui.block(this, 10));

        Button expCsv = Ui.button(this, "⬇   Exporter en CSV", Ui.ACCENT);
        expCsv.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                export(false);
            }
        });
        exportCard.addView(expCsv, Ui.block(this, 8));
        root.addView(exportCard, Ui.block(this, 14));

        Button about = Ui.ghostButton(this, "ℹ   À propos");
        about.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                about();
            }
        });
        root.addView(about, Ui.block(this, 12));

        TextView foot = Ui.muted(this, "EKOLAN Collecte 1.0 — données stockées localement "
                + "sur l'appareil, fonctionne hors connexion.");
        foot.setGravity(Gravity.CENTER);
        root.addView(foot, Ui.block(this, 14));

        setContentView(Ui.scroll(this, root));
    }

    private View header() {
        LinearLayout h = Ui.row(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColors(new int[]{Ui.PRIMARY, Ui.PRIMARY_DARK});
        bg.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        bg.setCornerRadius(Ui.dp(this, 12));
        h.setBackground(bg);
        int p = Ui.dp(this, 14);
        h.setPadding(p, p, p, p);
        h.setGravity(Gravity.CENTER_VERTICAL);

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.mipmap.ic_launcher);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                Ui.dp(this, 52), Ui.dp(this, 52));
        ip.rightMargin = Ui.dp(this, 12);
        h.addView(icon, ip);

        LinearLayout texts = Ui.column(this);
        TextView t = Ui.title(this, "EKOLAN Collecte");
        t.setTextColor(0xFFFFFFFF);
        texts.addView(t);
        TextView s = Ui.body(this, "Collecte d'information géographique de terrain");
        s.setTextColor(0xFFD7E8DF);
        s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        texts.addView(s);
        h.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return h;
    }

    @Override
    protected void onResume() {
        super.onResume();
        int n = Store.get(this).count();
        int nf = FormTemplate.load(this).size();
        boolean gps = false;
        try {
            LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
            gps = lm != null && lm.isProviderEnabled(LocationManager.GPS_PROVIDER);
        } catch (Exception e) {
            gps = false;
        }
        String s = n + (n == 1 ? " point enregistré" : " points enregistrés")
                + "\n" + nf + (nf == 1 ? " champ" : " champs") + " dans le formulaire"
                + "\nGPS de l'appareil : " + (gps ? "activé" : "désactivé");
        stats.setText(s);
    }

    private void export(boolean geo) {
        List<Obs> pts = Store.get(this).all();
        List<Field> fields = FormTemplate.load(this);
        if (pts.isEmpty()) {
            Toast.makeText(this, "Aucun point à exporter pour l'instant.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        pendingContent = geo ? Exporter.geojson(pts, fields) : Exporter.csv(pts, fields);
        String name = "ekolan_points_" + Exporter.stamp() + (geo ? ".geojson" : ".csv");
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(geo ? "application/json" : "text/csv");
        i.putExtra(Intent.EXTRA_TITLE, name);
        try {
            startActivityForResult(i, geo ? REQ_GEOJSON : REQ_CSV);
        } catch (ActivityNotFoundException e) {
            saveToAppFolder(name);
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_GEOJSON && req != REQ_CSV) {
            return;
        }
        if (res != RESULT_OK || data == null || data.getData() == null
                || pendingContent == null) {
            return;
        }
        Uri uri = data.getData();
        OutputStream out = null;
        try {
            out = getContentResolver().openOutputStream(uri);
            if (out == null) {
                throw new Exception("flux indisponible");
            }
            out.write(pendingContent.getBytes("UTF-8"));
            out.flush();
            new AlertDialog.Builder(this)
                    .setTitle("Export terminé")
                    .setMessage("Fichier enregistré :\n" + uri.toString())
                    .setPositiveButton("OK", null)
                    .show();
        } catch (Exception e) {
            Toast.makeText(this, "Échec de l'export : " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (Exception e) {
                    // ignoré
                }
            }
            pendingContent = null;
        }
    }

    /** Secours si aucun explorateur de fichiers n'est disponible. */
    private void saveToAppFolder(String name) {
        try {
            File dir = getExternalFilesDir(null);
            if (dir == null) {
                dir = getFilesDir();
            }
            File f = new File(dir, name);
            FileOutputStream fos = new FileOutputStream(f);
            fos.write(pendingContent.getBytes("UTF-8"));
            fos.close();
            new AlertDialog.Builder(this)
                    .setTitle("Export terminé")
                    .setMessage("Fichier enregistré dans :\n" + f.getAbsolutePath())
                    .setPositiveButton("OK", null)
                    .show();
        } catch (Exception e) {
            Toast.makeText(this, "Échec de l'export : " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        } finally {
            pendingContent = null;
        }
    }

    private void about() {
        String msg = "EKOLAN Collecte 1.0\n\n"
                + "Application légère de collecte d'information géographique :\n"
                + "• position GPS (latitude, longitude, altitude, précision)\n"
                + "• formulaire d'attributs entièrement personnalisable\n"
                + "• photo du site (facultative)\n"
                + "• stockage local SQLite, utilisable hors réseau\n"
                + "• carte des points (en ligne ou vue hors connexion)\n"
                + "• export GeoJSON / CSV vers QGIS, la carte EKOLAN ou un tableur\n\n"
                + "Inspirée du fonctionnement de QField (QGIS) mais écrite "
                + "spécifiquement pour EKOLAN, sans dépendance externe.";
        new AlertDialog.Builder(this)
                .setTitle("À propos")
                .setMessage(msg)
                .setPositiveButton("Fermer", null)
                .show();
    }
}
