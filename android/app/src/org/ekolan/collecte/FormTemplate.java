package org.ekolan.collecte;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Modèle de formulaire : la liste des champs saisis pour chaque point. */
public final class FormTemplate {

    private static final String PREFS = "ekolan_collecte";
    private static final String KEY = "form_template";

    private FormTemplate() {
    }

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static List<Field> defaults() {
        List<Field> l = new ArrayList<Field>();
        l.add(new Field("Nom du site", Field.TEXT, true, null));
        l.add(new Field("Catégorie", Field.CHOICE, false, new String[]{
                "Bâtiment public", "École", "Centre de santé", "Point d'eau",
                "Route / piste", "Marché", "Lieu de culte", "Autre"}));
        l.add(new Field("État", Field.CHOICE, false, new String[]{"Bon", "Moyen", "Mauvais"}));
        l.add(new Field("Accessible", Field.BOOL, false, null));
        l.add(new Field("Observations", Field.LONGTEXT, false, null));
        return l;
    }

    public static List<Field> load(Context c) {
        String raw = prefs(c).getString(KEY, null);
        if (raw == null) {
            List<Field> d = defaults();
            save(c, d);
            return d;
        }
        List<Field> l = new ArrayList<Field>();
        try {
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o != null) {
                    l.add(Field.fromJson(o));
                }
            }
        } catch (JSONException e) {
            return defaults();
        }
        if (l.isEmpty()) {
            return defaults();
        }
        return l;
    }

    public static void save(Context c, List<Field> fields) {
        JSONArray a = new JSONArray();
        for (int i = 0; i < fields.size(); i++) {
            try {
                a.put(fields.get(i).toJson());
            } catch (JSONException e) {
                // champ ignoré
            }
        }
        prefs(c).edit().putString(KEY, a.toString()).apply();
    }

    public static void reset(Context c) {
        save(c, defaults());
    }

    /** Garantit une clé unique dans la liste. */
    public static String uniqueKey(List<Field> fields, String base) {
        String k = base;
        int n = 2;
        boolean clash = true;
        while (clash) {
            clash = false;
            for (int i = 0; i < fields.size(); i++) {
                if (k.equals(fields.get(i).key)) {
                    clash = true;
                    break;
                }
            }
            if (clash) {
                k = base + "_" + n;
                n++;
            }
        }
        return k;
    }
}
