package org.ekolan.collecte;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Génération des fichiers d'export : GeoJSON (WGS84) et CSV. */
public final class Exporter {

    private Exporter() {
    }

    public static String stamp() {
        return new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date());
    }

    public static String geojson(List<Obs> points, List<Field> fields) {
        JSONObject root = new JSONObject();
        try {
            root.put("type", "FeatureCollection");
            JSONObject crs = new JSONObject();
            crs.put("type", "name");
            JSONObject crsProps = new JSONObject();
            crsProps.put("name", "urn:ogc:def:crs:OGC:1.3:CRS84");
            crs.put("properties", crsProps);
            root.put("crs", crs);
            root.put("generated_by", "EKOLAN Collecte 1.0");
            root.put("generated_at", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
                    .format(new Date()));

            JSONArray feats = new JSONArray();
            for (int i = 0; i < points.size(); i++) {
                Obs o = points.get(i);
                if (!o.hasPosition()) {
                    continue;
                }
                JSONObject f = new JSONObject();
                f.put("type", "Feature");
                f.put("id", o.id);

                JSONObject geom = new JSONObject();
                geom.put("type", "Point");
                JSONArray coords = new JSONArray();
                coords.put(round(o.lon, 7));
                coords.put(round(o.lat, 7));
                if (!Double.isNaN(o.alt)) {
                    coords.put(round(o.alt, 2));
                }
                geom.put("coordinates", coords);
                f.put("geometry", geom);

                JSONObject p = new JSONObject();
                p.put("id", o.id);
                p.put("date", o.isoDate());
                if (!Double.isNaN(o.acc)) {
                    p.put("precision_m", round(o.acc, 1));
                }
                if (!Double.isNaN(o.alt)) {
                    p.put("altitude_m", round(o.alt, 1));
                }
                if (o.photo != null) {
                    p.put("photo", o.photo);
                }
                for (int k = 0; k < fields.size(); k++) {
                    Field fl = fields.get(k);
                    p.put(fl.key, o.attr(fl.key));
                }
                f.put("properties", p);
                feats.put(f);
            }
            root.put("features", feats);
            return root.toString(2);
        } catch (JSONException e) {
            return "{\"type\":\"FeatureCollection\",\"features\":[]}";
        }
    }

    public static String csv(List<Obs> points, List<Field> fields) {
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF'); // BOM : Excel ouvre l'UTF-8 correctement
        String[] head = new String[]{"id", "date", "latitude", "longitude",
                "altitude_m", "precision_m", "photo"};
        for (int i = 0; i < head.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(q(head[i]));
        }
        for (int k = 0; k < fields.size(); k++) {
            sb.append(',').append(q(fields.get(k).label));
        }
        sb.append("\r\n");

        for (int i = 0; i < points.size(); i++) {
            Obs o = points.get(i);
            sb.append(q(String.valueOf(o.id))).append(',');
            sb.append(q(o.isoDate())).append(',');
            sb.append(num(o.lat, 7)).append(',');
            sb.append(num(o.lon, 7)).append(',');
            sb.append(num(o.alt, 1)).append(',');
            sb.append(num(o.acc, 1)).append(',');
            sb.append(q(o.photo == null ? "" : o.photo));
            for (int k = 0; k < fields.size(); k++) {
                sb.append(',').append(q(o.attr(fields.get(k).key)));
            }
            sb.append("\r\n");
        }
        return sb.toString();
    }

    private static String num(double v, int dec) {
        if (Double.isNaN(v)) {
            return "";
        }
        return String.format(Locale.US, "%." + dec + "f", v);
    }

    private static String q(String s) {
        if (s == null) {
            s = "";
        }
        String e = s.replace("\"", "\"\"").replace("\r", " ").replace("\n", " ");
        return "\"" + e + "\"";
    }

    private static double round(double v, int dec) {
        double f = Math.pow(10, dec);
        return Math.round(v * f) / f;
    }
}
