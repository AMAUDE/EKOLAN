package org.ekolan.collecte;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Fiche de collecte : position GPS + attributs du modèle de formulaire. */
public class CaptureActivity extends Activity implements LocationListener {

    public static final String EXTRA_ID = "point_id";

    private static final int REQ_PERM = 1;
    private static final int REQ_PHOTO = 20;

    private static final int SRC_GPS = 0;
    private static final int SRC_MANUAL = 1;
    private static final int SRC_STORED = 2;

    private static final String EMPTY_CHOICE = "— non renseigné —";

    private List<Field> fields;
    private final List<View> inputs = new ArrayList<View>();

    private Obs obs;
    private boolean editing;

    private LocationManager lm;
    private Location best;
    private int fixCount;
    private int source = SRC_GPS;

    private TextView posText;
    private TextView posMeta;
    private LinearLayout manualBox;
    private EditText latIn;
    private EditText lonIn;
    private ImageView photoView;
    private TextView photoInfo;
    private String photoPath;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        fields = FormTemplate.load(this);
        long id = getIntent().getLongExtra(EXTRA_ID, -1);
        if (id > 0) {
            obs = Store.get(this).byId(id);
        }
        if (obs == null) {
            obs = new Obs();
            editing = false;
            source = SRC_GPS;
        } else {
            editing = true;
            source = SRC_STORED;
            photoPath = obs.photo;
        }
        setTitle(editing ? "Modifier le point #" + obs.id : "Nouveau point");

        LinearLayout root = Ui.screen(this);
        root.addView(positionCard());
        root.addView(formCard(), Ui.block(this, 12));
        root.addView(photoCard(), Ui.block(this, 12));

        Button save = Ui.button(this, "💾   Enregistrer", Ui.PRIMARY);
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                save();
            }
        });
        root.addView(save, Ui.block(this, 14));

        if (editing) {
            Button del = Ui.button(this, "🗑   Supprimer ce point", Ui.DANGER);
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    confirmDelete();
                }
            });
            root.addView(del, Ui.block(this, 8));
        }

        Button cancel = Ui.ghostButton(this, "Annuler");
        cancel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        root.addView(cancel, Ui.block(this, 8));

        setContentView(Ui.scroll(this, root));
        refreshPosition();
    }

    // ---------------------------------------------------------------- interface

    private View positionCard() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.label(this, "Position (WGS84)"));

        posText = Ui.body(this, "En attente du signal GPS…");
        posText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        posText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        posText.setLayoutParams(Ui.block(this, 8));
        c.addView(posText);

        posMeta = Ui.muted(this, "");
        posMeta.setLayoutParams(Ui.block(this, 4));
        c.addView(posMeta);

        LinearLayout row = Ui.row(this);
        Button gps = Ui.ghostButton(this, "📍  GPS");
        gps.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                source = SRC_GPS;
                manualBox.setVisibility(View.GONE);
                best = null;
                fixCount = 0;
                refreshPosition();
                startGps();
            }
        });
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        half.rightMargin = Ui.dp(this, 6);
        row.addView(gps, half);

        Button man = Ui.ghostButton(this, "✏  Saisie manuelle");
        man.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Double la = null;
                Double lo = null;
                if (best != null) {
                    la = Double.valueOf(best.getLatitude());
                    lo = Double.valueOf(best.getLongitude());
                } else if (obs.hasPosition()) {
                    la = Double.valueOf(obs.lat);
                    lo = Double.valueOf(obs.lon);
                }
                if (la != null && latIn.getText().length() == 0) {
                    latIn.setText(String.format(Locale.US, "%.6f", la));
                    lonIn.setText(String.format(Locale.US, "%.6f", lo));
                }
                source = SRC_MANUAL;
                stopGps();
                manualBox.setVisibility(View.VISIBLE);
                refreshPosition();
            }
        });
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(man, half2);
        c.addView(row, Ui.block(this, 10));

        manualBox = Ui.column(this);
        manualBox.setVisibility(View.GONE);
        latIn = Ui.input(this, "Latitude, ex. 5.316667");
        latIn.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        manualBox.addView(Ui.label(this, "Latitude"), Ui.block(this, 8));
        manualBox.addView(latIn);
        lonIn = Ui.input(this, "Longitude, ex. -4.033333");
        lonIn.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        manualBox.addView(Ui.label(this, "Longitude"), Ui.block(this, 8));
        manualBox.addView(lonIn);
        c.addView(manualBox);

        return c;
    }

    private View formCard() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.label(this, "Attributs du site"));
        inputs.clear();

        for (int i = 0; i < fields.size(); i++) {
            Field f = fields.get(i);
            String lab = f.label + (f.required ? " *" : "");
            c.addView(Ui.label(this, lab), Ui.block(this, 12));
            String current = obs.attr(f.key);

            if (Field.CHOICE.equals(f.type)) {
                Spinner sp = new Spinner(this);
                List<String> opts = new ArrayList<String>();
                opts.add(EMPTY_CHOICE);
                for (int k = 0; k < f.options.size(); k++) {
                    opts.add(f.options.get(k));
                }
                ArrayAdapter<String> ad = new ArrayAdapter<String>(this,
                        android.R.layout.simple_spinner_item, opts);
                ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                sp.setAdapter(ad);
                int sel = opts.indexOf(current);
                sp.setSelection(sel > 0 ? sel : 0);
                c.addView(sp, Ui.block(this, 4));
                inputs.add(sp);
            } else if (Field.BOOL.equals(f.type)) {
                CheckBox cb = new CheckBox(this);
                cb.setText("Oui");
                cb.setTextColor(Ui.TEXT);
                cb.setChecked("Oui".equalsIgnoreCase(current) || "true".equalsIgnoreCase(current));
                c.addView(cb, Ui.block(this, 4));
                inputs.add(cb);
            } else {
                EditText e = Ui.input(this, f.label);
                if (Field.NUMBER.equals(f.type)) {
                    e.setInputType(InputType.TYPE_CLASS_NUMBER
                            | InputType.TYPE_NUMBER_FLAG_DECIMAL
                            | InputType.TYPE_NUMBER_FLAG_SIGNED);
                } else if (Field.LONGTEXT.equals(f.type)) {
                    e.setSingleLine(false);
                    e.setInputType(InputType.TYPE_CLASS_TEXT
                            | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                            | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
                    e.setMinLines(3);
                    e.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
                }
                e.setText(current);
                c.addView(e, Ui.block(this, 4));
                inputs.add(e);
            }
        }
        return c;
    }

    private View photoCard() {
        LinearLayout c = Ui.card(this);
        c.addView(Ui.label(this, "Photo du site (facultative)"));

        photoInfo = Ui.muted(this, "Aucune photo");
        photoInfo.setLayoutParams(Ui.block(this, 6));
        c.addView(photoInfo);

        photoView = new ImageView(this);
        photoView.setVisibility(View.GONE);
        photoView.setAdjustViewBounds(true);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 160));
        pp.topMargin = Ui.dp(this, 8);
        photoView.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        c.addView(photoView, pp);

        LinearLayout row = Ui.row(this);
        Button take = Ui.ghostButton(this, "📷  Prendre une photo");
        take.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                takePhoto();
            }
        });
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        half.rightMargin = Ui.dp(this, 6);
        row.addView(take, half);

        Button clear = Ui.ghostButton(this, "✖  Retirer");
        clear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                photoPath = null;
                showPhoto();
            }
        });
        row.addView(clear, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(row, Ui.block(this, 10));

        showPhoto();
        return c;
    }

    private void showPhoto() {
        if (photoPath == null) {
            photoInfo.setText("Aucune photo");
            photoView.setVisibility(View.GONE);
            return;
        }
        File f = new File(photoPath);
        if (!f.exists()) {
            photoInfo.setText("Photo introuvable : " + photoPath);
            photoView.setVisibility(View.GONE);
            return;
        }
        photoInfo.setText(f.getName() + " (" + (f.length() / 1024) + " Ko)");
        Bitmap bmp = BitmapFactory.decodeFile(photoPath);
        if (bmp != null) {
            photoView.setImageBitmap(bmp);
            photoView.setVisibility(View.VISIBLE);
        }
    }

    private void takePhoto() {
        try {
            startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE), REQ_PHOTO);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Aucune application appareil photo trouvée.",
                    Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PHOTO || res != RESULT_OK || data == null || data.getExtras() == null) {
            return;
        }
        Object o = data.getExtras().get("data");
        if (!(o instanceof Bitmap)) {
            Toast.makeText(this, "Photo non récupérée.", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            File dir = getExternalFilesDir("photos");
            if (dir == null) {
                dir = new File(getFilesDir(), "photos");
            }
            dir.mkdirs();
            File f = new File(dir, "ekolan_" + System.currentTimeMillis() + ".jpg");
            FileOutputStream fos = new FileOutputStream(f);
            ((Bitmap) o).compress(Bitmap.CompressFormat.JPEG, 90, fos);
            fos.close();
            photoPath = f.getAbsolutePath();
            showPhoto();
        } catch (Exception e) {
            Toast.makeText(this, "Échec d'enregistrement de la photo : " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    // ------------------------------------------------------------------- GPS

    private boolean hasPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void startGps() {
        if (source != SRC_GPS) {
            return;
        }
        if (!hasPermission()) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_PERM);
            return;
        }
        lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (lm == null) {
            posMeta.setText("Service de localisation indisponible.");
            return;
        }
        try {
            boolean any = false;
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this);
                any = true;
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2000, 0, this);
                any = true;
            }
            if (!any) {
                posMeta.setText("Localisation désactivée : activez le GPS dans les réglages, "
                        + "ou utilisez la saisie manuelle.");
                return;
            }
            Location last = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (last == null) {
                last = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            }
            if (last != null && System.currentTimeMillis() - last.getTime() < 180000) {
                consider(last);
            }
        } catch (SecurityException e) {
            posMeta.setText("Permission de localisation refusée.");
        }
    }

    private void stopGps() {
        if (lm != null) {
            try {
                lm.removeUpdates(this);
            } catch (SecurityException e) {
                // ignoré
            }
        }
    }

    private void consider(Location loc) {
        if (loc == null) {
            return;
        }
        fixCount++;
        if (best == null
                || loc.getAccuracy() <= best.getAccuracy()
                || loc.getTime() - best.getTime() > 15000) {
            best = loc;
        }
        refreshPosition();
    }

    public void onLocationChanged(Location loc) {
        consider(loc);
    }

    public void onStatusChanged(String provider, int status, Bundle extras) {
    }

    public void onProviderEnabled(String provider) {
        startGps();
    }

    public void onProviderDisabled(String provider) {
        posMeta.setText("Fournisseur désactivé : " + provider);
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] results) {
        if (req == REQ_PERM) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
                startGps();
            } else {
                posMeta.setText("Sans permission de localisation, utilisez la saisie manuelle.");
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (source == SRC_GPS) {
            startGps();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopGps();
    }

    private Double currentLat() {
        if (source == SRC_GPS && best != null) {
            return Double.valueOf(best.getLatitude());
        }
        if (source == SRC_STORED && obs.hasPosition()) {
            return Double.valueOf(obs.lat);
        }
        if (source == SRC_MANUAL) {
            Double d = parse(latIn.getText().toString());
            if (d != null) {
                return d;
            }
            if (obs.hasPosition()) {
                return Double.valueOf(obs.lat);
            }
        }
        return null;
    }

    private Double currentLon() {
        if (source == SRC_GPS && best != null) {
            return Double.valueOf(best.getLongitude());
        }
        if (source == SRC_STORED && obs.hasPosition()) {
            return Double.valueOf(obs.lon);
        }
        if (source == SRC_MANUAL) {
            Double d = parse(lonIn.getText().toString());
            if (d != null) {
                return d;
            }
            if (obs.hasPosition()) {
                return Double.valueOf(obs.lon);
            }
        }
        return null;
    }

    private void refreshPosition() {
        if (source == SRC_MANUAL) {
            posText.setText("Saisie manuelle");
            posMeta.setText("Entrez les coordonnées en degrés décimaux (WGS84).");
            return;
        }
        if (source == SRC_STORED && obs.hasPosition()) {
            posText.setText(obs.coordText());
            StringBuilder sb = new StringBuilder();
            sb.append("Position enregistrée le ").append(obs.dateText());
            if (!Double.isNaN(obs.acc)) {
                sb.append(" · précision ").append(String.format(Locale.FRANCE, "%.0f m", obs.acc));
            }
            sb.append("\nAppuyez sur GPS pour la mettre à jour.");
            posMeta.setText(sb.toString());
            return;
        }
        if (best == null) {
            posText.setText("En attente du signal GPS…");
            posMeta.setText("Restez à l'extérieur, écran allumé. "
                    + "Vous pouvez aussi saisir les coordonnées à la main.");
            return;
        }
        posText.setText(String.format(Locale.US, "%.6f, %.6f",
                best.getLatitude(), best.getLongitude()));
        StringBuilder sb = new StringBuilder();
        sb.append("précision ");
        sb.append(best.hasAccuracy()
                ? String.format(Locale.FRANCE, "%.0f m", best.getAccuracy()) : "inconnue");
        if (best.hasAltitude()) {
            sb.append(" · altitude ").append(String.format(Locale.FRANCE, "%.0f m",
                    best.getAltitude()));
        }
        sb.append(" · source ").append(best.getProvider());
        sb.append(" · ").append(fixCount).append(" mesure(s)");
        posMeta.setText(sb.toString());
    }

    // ---------------------------------------------------------------- sauvegarde

    private Double parse(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim().replace(',', '.');
        if (t.length() == 0) {
            return null;
        }
        try {
            return Double.valueOf(Double.parseDouble(t));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void save() {
        double lat;
        double lon;
        double alt = obs.alt;
        double acc = obs.acc;

        if (source == SRC_MANUAL) {
            Double la = parse(latIn.getText().toString());
            Double lo = parse(lonIn.getText().toString());
            if (la == null || lo == null) {
                Toast.makeText(this, "Latitude et longitude sont obligatoires.",
                        Toast.LENGTH_LONG).show();
                return;
            }
            lat = la.doubleValue();
            lon = lo.doubleValue();
            alt = Double.NaN;
            acc = Double.NaN;
        } else if (source == SRC_GPS) {
            if (best == null) {
                Toast.makeText(this, "Aucune position GPS reçue pour l'instant. "
                        + "Patientez ou utilisez la saisie manuelle.", Toast.LENGTH_LONG).show();
                return;
            }
            lat = best.getLatitude();
            lon = best.getLongitude();
            alt = best.hasAltitude() ? best.getAltitude() : Double.NaN;
            acc = best.hasAccuracy() ? best.getAccuracy() : Double.NaN;
        } else {
            if (!obs.hasPosition()) {
                Toast.makeText(this, "Ce point n'a pas de position.", Toast.LENGTH_LONG).show();
                return;
            }
            lat = obs.lat;
            lon = obs.lon;
        }

        if (lat < -90 || lat > 90 || lon < -180 || lon > 180) {
            Toast.makeText(this, "Coordonnées hors limites (lat -90..90, lon -180..180).",
                    Toast.LENGTH_LONG).show();
            return;
        }

        for (int i = 0; i < fields.size(); i++) {
            Field f = fields.get(i);
            String v = readInput(i);
            if (f.required && v.trim().length() == 0) {
                Toast.makeText(this, "Le champ « " + f.label + " » est obligatoire.",
                        Toast.LENGTH_LONG).show();
                return;
            }
            obs.setAttr(f.key, v);
        }

        obs.lat = lat;
        obs.lon = lon;
        obs.alt = alt;
        obs.acc = acc;
        obs.photo = photoPath;
        if (!editing) {
            obs.createdAt = System.currentTimeMillis();
        }
        Store.get(this).save(obs);
        Toast.makeText(this, editing ? "Point mis à jour." : "Point enregistré.",
                Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK);
        finish();
    }

    private String readInput(int i) {
        View v = inputs.get(i);
        if (v instanceof Spinner) {
            Object sel = ((Spinner) v).getSelectedItem();
            String s = sel == null ? "" : sel.toString();
            return EMPTY_CHOICE.equals(s) ? "" : s;
        }
        if (v instanceof CheckBox) {
            return ((CheckBox) v).isChecked() ? "Oui" : "Non";
        }
        if (v instanceof EditText) {
            return ((EditText) v).getText().toString().trim();
        }
        return "";
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle("Supprimer ce point ?")
                .setMessage("Cette action est définitive.")
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Supprimer", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        Store.get(CaptureActivity.this).delete(obs.id);
                        Toast.makeText(CaptureActivity.this, "Point supprimé.",
                                Toast.LENGTH_SHORT).show();
                        setResult(RESULT_OK);
                        finish();
                    }
                })
                .show();
    }
}
