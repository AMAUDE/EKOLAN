package org.ekolan.collecte;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.location.LocationManager;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.CheckBox;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLocationManager;

import java.util.ArrayList;
import java.util.List;

/** Tests de bon fonctionnement exécutés sur la JVM (Robolectric). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 27)
public class SmokeTest {

    @Before
    public void freshStore() {
        // Robolectric réinitialise SQLite entre les tests : on repart d'une
        // instance neuve pour ne pas garder un pointeur de connexion périmé.
        Store.closeInstance();
    }

    @After
    public void closeStore() {
        Store.closeInstance();
    }

    // ------------------------------------------------------------- utilitaires

    private static List<View> flatten(View v) {
        List<View> out = new ArrayList<View>();
        collect(v, out);
        return out;
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                collect(g.getChildAt(i), out);
            }
        }
    }

    private static View root(Activity a) {
        return a.findViewById(android.R.id.content);
    }

    private static Button button(Activity a, String contains) {
        List<View> all = flatten(root(a));
        for (View v : all) {
            if (v instanceof Button && ((Button) v).getText().toString().contains(contains)) {
                return (Button) v;
            }
        }
        throw new AssertionError("Bouton introuvable : " + contains);
    }

    private static List<EditText> edits(Activity a) {
        List<EditText> out = new ArrayList<EditText>();
        for (View v : flatten(root(a))) {
            if (v instanceof EditText) {
                out.add((EditText) v);
            }
        }
        return out;
    }

    private static String texts(Activity a) {
        StringBuilder sb = new StringBuilder();
        for (View v : flatten(root(a))) {
            if (v instanceof TextView) {
                sb.append(((TextView) v).getText()).append('\n');
            }
        }
        return sb.toString();
    }

    private static <T> T findOfType(Activity a, Class<T> type) {
        for (View v : flatten(root(a))) {
            if (type.isInstance(v)) {
                return type.cast(v);
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ tests

    @Test
    public void accueilSAffiche() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        assertNotNull(a);
        String t = texts(a);
        assertTrue(t.contains("EKOLAN Collecte"));
        assertTrue(t.contains("0 point"));
        assertTrue(t.contains("5 champs dans le formulaire"));
    }

    @Test
    public void accueilOuvreLaFicheDeCollecte() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        button(a, "Nouveau point").performClick();
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(CaptureActivity.class.getName(), next.getComponent().getClassName());
    }

    @Test
    public void saisieManuelleEnregistreUnPoint() {
        CaptureActivity a = Robolectric.buildActivity(CaptureActivity.class).setup().get();
        button(a, "Saisie manuelle").performClick();

        List<EditText> e = edits(a);
        // 0 = latitude, 1 = longitude, 2 = "Nom du site", 3 = "Observations"
        assertTrue(e.size() >= 4);
        e.get(0).setText("5,316667");          // virgule décimale acceptée
        e.get(1).setText("-4.033333");
        e.get(2).setText("École de Yopougon");
        e.get(3).setText("Bâtiment en dur, 6 classes");

        button(a, "Enregistrer").performClick();

        List<Obs> pts = Store.get(RuntimeEnvironment.application).all();
        assertEquals(1, pts.size());
        Obs o = pts.get(0);
        assertEquals(5.316667, o.lat, 0.000001);
        assertEquals(-4.033333, o.lon, 0.000001);
        assertEquals("École de Yopougon", o.attr("nom_du_site"));
        assertEquals("Bâtiment en dur, 6 classes", o.attr("observations"));
    }

    @Test
    public void champObligatoireBloqueLEnregistrement() {
        CaptureActivity a = Robolectric.buildActivity(CaptureActivity.class).setup().get();
        button(a, "Saisie manuelle").performClick();
        List<EditText> e = edits(a);
        e.get(0).setText("5.3");
        e.get(1).setText("-4.0");
        // "Nom du site" laissé vide -> refus
        button(a, "Enregistrer").performClick();
        assertEquals(0, Store.get(RuntimeEnvironment.application).count());
    }

    @Test
    public void listeAfficheLesPoints() {
        seed("Marché de Cocody", 5.35, -3.99);
        PointListActivity a = Robolectric.buildActivity(PointListActivity.class).setup().get();
        ListView lv = findOfType(a, ListView.class);
        assertNotNull(lv);
        assertEquals(1, lv.getAdapter().getCount());
        View row = lv.getAdapter().getView(0, null, lv);
        StringBuilder sb = new StringBuilder();
        for (View v : flatten(row)) {
            if (v instanceof TextView) {
                sb.append(((TextView) v).getText()).append('\n');
            }
        }
        assertTrue(sb.toString().contains("Marché de Cocody"));
        assertTrue(sb.toString().contains("5.350000, -3.990000"));
    }

    @Test
    public void carteHorsConnexionPuisEnLigne() {
        seed("Point A", 5.3, -4.0);
        MapActivity a = Robolectric.buildActivity(MapActivity.class).setup().get();
        button(a, "Vue hors connexion").performClick();
        assertNotNull(findOfType(a, OfflineMapView.class));
        button(a, "Fond OpenStreetMap").performClick();
        WebView w = findOfType(a, WebView.class);
        assertNotNull(w);
        String html = Shadows.shadowOf(w).getLastLoadDataWithBaseURL().data;
        assertTrue(html.contains("FeatureCollection"));
        assertTrue(html.contains("leaflet"));
    }

    @Test
    public void editeurDeFormulaireAjouteUnChamp() {
        FormEditorActivity a = Robolectric.buildActivity(FormEditorActivity.class).setup().get();
        ListView lv = findOfType(a, ListView.class);
        assertNotNull(lv);
        assertEquals(5, lv.getAdapter().getCount());

        List<Field> f = FormTemplate.load(RuntimeEnvironment.application);
        f.add(new Field("Nombre d'habitants", Field.NUMBER, false, null));
        FormTemplate.save(RuntimeEnvironment.application, f);
        List<Field> reloaded = FormTemplate.load(RuntimeEnvironment.application);
        assertEquals(6, reloaded.size());
        assertEquals("nombre_d_habitants", reloaded.get(5).key);
        assertEquals(Field.NUMBER, reloaded.get(5).type);
        FormTemplate.reset(RuntimeEnvironment.application);
    }

    @Test
    public void exportGeojsonEtCsv() throws Exception {
        seed("École de Bingerville", 5.3554, -3.8899);
        seed("Point d'eau", 5.4, -3.95);
        List<Obs> pts = Store.get(RuntimeEnvironment.application).all();
        List<Field> fields = FormTemplate.load(RuntimeEnvironment.application);

        JSONObject gj = new JSONObject(Exporter.geojson(pts, fields));
        assertEquals("FeatureCollection", gj.getString("type"));
        JSONArray feats = gj.getJSONArray("features");
        assertEquals(2, feats.length());
        JSONObject f0 = feats.getJSONObject(0);
        assertEquals("Point", f0.getJSONObject("geometry").getString("type"));
        JSONArray c = f0.getJSONObject("geometry").getJSONArray("coordinates");
        // GeoJSON = [longitude, latitude]
        assertEquals(-3.95, c.getDouble(0), 0.0001);
        assertEquals(5.4, c.getDouble(1), 0.0001);
        assertTrue(f0.getJSONObject("properties").has("nom_du_site"));

        String csv = Exporter.csv(pts, fields);
        String[] lines = csv.split("\r\n");
        assertEquals(3, lines.length);
        assertTrue(lines[0].contains("latitude"));
        assertTrue(lines[0].contains("Nom du site"));
        assertTrue(csv.contains("École de Bingerville"));
    }

    @Test
    public void clesTechniquesSansAccent() {
        assertEquals("nom_du_site", Field.slug("Nom du site"));
        assertEquals("point_d_eau", Field.slug("Point d'eau"));
        assertEquals("categorie", Field.slug("Catégorie"));
        assertEquals("etat_general", Field.slug("État général"));
    }

    @Test
    public void positionGpsRecueEtEnregistree() {
        Shadows.shadowOf(RuntimeEnvironment.application)
                .grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION);
        LocationManager lm = (LocationManager) RuntimeEnvironment.application
                .getSystemService(Context.LOCATION_SERVICE);
        ShadowLocationManager slm = Shadows.shadowOf(lm);
        slm.setProviderEnabled(LocationManager.GPS_PROVIDER, true);

        CaptureActivity a = Robolectric.buildActivity(CaptureActivity.class).setup().get();

        Location loc = new Location(LocationManager.GPS_PROVIDER);
        loc.setLatitude(5.348000);
        loc.setLongitude(-4.027000);
        loc.setAccuracy(6.5f);
        loc.setAltitude(38.0);
        loc.setTime(System.currentTimeMillis());
        slm.simulateLocation(loc);

        String t = texts(a);
        assertTrue("position affichée : " + t, t.contains("5.348000, -4.027000"));
        assertTrue(t.contains("précision 7 m") || t.contains("précision 6 m"));

        edits(a).get(2).setText("Pont HKB");
        button(a, "Enregistrer").performClick();

        List<Obs> pts = Store.get(RuntimeEnvironment.application).all();
        assertEquals(1, pts.size());
        Obs o = pts.get(0);
        assertEquals(5.348, o.lat, 0.000001);
        assertEquals(-4.027, o.lon, 0.000001);
        assertEquals(6.5, o.acc, 0.01);
        assertEquals(38.0, o.alt, 0.01);
        assertEquals("Pont HKB", o.attr("nom_du_site"));
    }

    @Test
    public void modificationDUnPointExistant() {
        long id = seed("Ancien nom", 5.1, -4.1);
        Intent i = new Intent(RuntimeEnvironment.application, CaptureActivity.class);
        i.putExtra(CaptureActivity.EXTRA_ID, id);
        CaptureActivity a = Robolectric.buildActivity(CaptureActivity.class, i).setup().get();

        assertTrue(texts(a).contains("5.100000, -4.100000"));
        List<EditText> e = edits(a);
        assertEquals("Ancien nom", e.get(2).getText().toString());
        e.get(2).setText("Nouveau nom");
        button(a, "Enregistrer").performClick();

        assertEquals(1, Store.get(RuntimeEnvironment.application).count());
        Obs o = Store.get(RuntimeEnvironment.application).byId(id);
        assertEquals("Nouveau nom", o.attr("nom_du_site"));
        assertEquals(5.1, o.lat, 0.000001);
    }

    @Test
    public void formulairePersonnaliseListeEtOuiNon() {
        List<Field> f = new ArrayList<Field>();
        f.add(new Field("Village", Field.TEXT, true, null));
        f.add(new Field("Type d'ouvrage", Field.CHOICE, false,
                new String[]{"Forage", "Puits", "Château d'eau"}));
        f.add(new Field("Fonctionnel", Field.BOOL, false, null));
        FormTemplate.save(RuntimeEnvironment.application, f);

        CaptureActivity a = Robolectric.buildActivity(CaptureActivity.class).setup().get();
        button(a, "Saisie manuelle").performClick();
        List<EditText> e = edits(a);
        e.get(0).setText("5.30");
        e.get(1).setText("-4.02");
        e.get(2).setText("Anyama");

        Spinner sp = findOfType(a, Spinner.class);
        assertNotNull(sp);
        assertEquals(4, sp.getAdapter().getCount());   // 3 choix + "non renseigné"
        sp.setSelection(2);                            // Puits
        CheckBox cb = findOfType(a, CheckBox.class);
        assertNotNull(cb);
        cb.setChecked(true);

        button(a, "Enregistrer").performClick();

        List<Obs> pts = Store.get(RuntimeEnvironment.application).all();
        assertEquals(1, pts.size());
        Obs o = pts.get(0);
        assertEquals("Anyama", o.attr("village"));
        assertEquals("Puits", o.attr("type_d_ouvrage"));
        assertEquals("Oui", o.attr("fonctionnel"));
        FormTemplate.reset(RuntimeEnvironment.application);
    }

    private long seed(String nom, double lat, double lon) {
        Obs o = new Obs();
        o.lat = lat;
        o.lon = lon;
        o.acc = 7.5;
        o.setAttr("nom_du_site", nom);
        return Store.get(RuntimeEnvironment.application).save(o);
    }
}
