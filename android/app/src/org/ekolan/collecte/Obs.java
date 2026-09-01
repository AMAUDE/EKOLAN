package org.ekolan.collecte;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Une observation : une position GPS + les attributs saisis. */
public class Obs {

    public long id = -1;
    public long createdAt = System.currentTimeMillis();
    public double lat = Double.NaN;
    public double lon = Double.NaN;
    public double alt = Double.NaN;
    public double acc = Double.NaN;
    public String photo = null;
    public JSONObject attrs = new JSONObject();

    public boolean hasPosition() {
        return !Double.isNaN(lat) && !Double.isNaN(lon);
    }

    public String attr(String key) {
        if (attrs == null) {
            return "";
        }
        return attrs.optString(key, "");
    }

    public void setAttr(String key, String value) {
        try {
            attrs.put(key, value);
        } catch (JSONException e) {
            // ignoré
        }
    }

    public String titleFor(java.util.List<Field> fields) {
        for (int i = 0; i < fields.size(); i++) {
            String v = attr(fields.get(i).key);
            if (v != null && v.trim().length() > 0) {
                return v.trim();
            }
        }
        return "Point " + (id > 0 ? "#" + id : "");
    }

    public String coordText() {
        if (!hasPosition()) {
            return "position inconnue";
        }
        return String.format(Locale.US, "%.6f, %.6f", lat, lon);
    }

    public String dateText() {
        SimpleDateFormat f = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE);
        return f.format(new Date(createdAt));
    }

    public String isoDate() {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
        return f.format(new Date(createdAt));
    }
}
