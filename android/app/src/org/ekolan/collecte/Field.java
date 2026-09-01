package org.ekolan.collecte;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

/** Un champ du formulaire de collecte (modèle personnalisable par l'utilisateur). */
public class Field {

    public static final String TEXT = "texte";
    public static final String LONGTEXT = "texte_long";
    public static final String NUMBER = "nombre";
    public static final String CHOICE = "liste";
    public static final String BOOL = "oui_non";

    public static final String[] TYPES = {TEXT, LONGTEXT, NUMBER, CHOICE, BOOL};
    public static final String[] TYPE_LABELS = {
            "Texte court", "Texte long", "Nombre", "Liste de choix", "Oui / Non"};

    public String key;
    public String label;
    public String type = TEXT;
    public boolean required = false;
    public List<String> options = new ArrayList<String>();

    public Field() {
    }

    public Field(String label, String type, boolean required, String[] options) {
        this.label = label;
        this.key = slug(label);
        this.type = type;
        this.required = required;
        if (options != null) {
            for (int i = 0; i < options.length; i++) {
                this.options.add(options[i]);
            }
        }
    }

    public String typeLabel() {
        for (int i = 0; i < TYPES.length; i++) {
            if (TYPES[i].equals(type)) {
                return TYPE_LABELS[i];
            }
        }
        return TEXT;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("key", key);
        o.put("label", label);
        o.put("type", type);
        o.put("required", required);
        JSONArray a = new JSONArray();
        for (int i = 0; i < options.size(); i++) {
            a.put(options.get(i));
        }
        o.put("options", a);
        return o;
    }

    public static Field fromJson(JSONObject o) throws JSONException {
        Field f = new Field();
        f.label = o.optString("label", "Champ");
        f.key = o.optString("key", slug(f.label));
        f.type = o.optString("type", TEXT);
        f.required = o.optBoolean("required", false);
        JSONArray a = o.optJSONArray("options");
        if (a != null) {
            for (int i = 0; i < a.length(); i++) {
                f.options.add(a.optString(i));
            }
        }
        return f;
    }

    /** Transforme un libellé en clé technique : "Point d'eau" -> "point_d_eau". */
    public static String slug(String label) {
        if (label == null) {
            return "champ";
        }
        String s = Normalizer.normalize(label, Normalizer.Form.NFD);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') {
                sb.append(ch);
            } else if (ch >= 'a' && ch <= 'z') {
                sb.append(ch);
            } else if (ch >= 'A' && ch <= 'Z') {
                sb.append(Character.toLowerCase(ch));
            } else if (Character.getType(ch) == Character.NON_SPACING_MARK) {
                // accent supprimé
            } else {
                if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '_') {
                    sb.append('_');
                }
            }
        }
        while (sb.length() > 0 && sb.charAt(sb.length() - 1) == '_') {
            sb.deleteCharAt(sb.length() - 1);
        }
        if (sb.length() == 0) {
            return "champ";
        }
        return sb.toString();
    }
}
