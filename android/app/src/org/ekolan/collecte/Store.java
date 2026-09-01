package org.ekolan.collecte;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Base SQLite locale : tout reste sur le téléphone, aucun serveur requis. */
public class Store extends SQLiteOpenHelper {

    private static final String DB = "ekolan_collecte.db";
    private static final int VERSION = 1;
    private static final String T = "points";

    private static Store instance;

    public static synchronized Store get(Context c) {
        if (instance == null) {
            instance = new Store(c.getApplicationContext());
        }
        return instance;
    }

    private Store(Context c) {
        super(c, DB, null, VERSION);
    }

    /** Ferme et oublie l'instance courante (utilisé par les tests JVM). */
    public static synchronized void closeInstance() {
        if (instance != null) {
            try {
                instance.close();
            } catch (Exception e) {
                // base déjà fermée : rien à faire
            }
            instance = null;
        }
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + T + " ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "created_at INTEGER NOT NULL,"
                + "lat REAL, lon REAL, alt REAL, acc REAL,"
                + "photo TEXT, attrs TEXT)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        // Version 1 : rien à migrer pour l'instant.
    }

    private ContentValues values(Obs o) {
        ContentValues v = new ContentValues();
        v.put("created_at", o.createdAt);
        v.put("lat", Double.isNaN(o.lat) ? null : Double.valueOf(o.lat));
        v.put("lon", Double.isNaN(o.lon) ? null : Double.valueOf(o.lon));
        v.put("alt", Double.isNaN(o.alt) ? null : Double.valueOf(o.alt));
        v.put("acc", Double.isNaN(o.acc) ? null : Double.valueOf(o.acc));
        v.put("photo", o.photo);
        v.put("attrs", o.attrs == null ? "{}" : o.attrs.toString());
        return v;
    }

    public long save(Obs o) {
        SQLiteDatabase db = getWritableDatabase();
        if (o.id > 0) {
            db.update(T, values(o), "_id=?", new String[]{String.valueOf(o.id)});
            return o.id;
        }
        long id = db.insert(T, null, values(o));
        o.id = id;
        return id;
    }

    public void delete(long id) {
        getWritableDatabase().delete(T, "_id=?", new String[]{String.valueOf(id)});
    }

    public void deleteAll() {
        getWritableDatabase().delete(T, null, null);
    }

    public int count() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM " + T, null);
        int n = 0;
        try {
            if (c.moveToFirst()) {
                n = c.getInt(0);
            }
        } finally {
            c.close();
        }
        return n;
    }

    public Obs byId(long id) {
        Cursor c = getReadableDatabase().query(T, null, "_id=?",
                new String[]{String.valueOf(id)}, null, null, null);
        try {
            if (c.moveToFirst()) {
                return read(c);
            }
        } finally {
            c.close();
        }
        return null;
    }

    public List<Obs> all() {
        List<Obs> out = new ArrayList<Obs>();
        Cursor c = getReadableDatabase().query(T, null, null, null, null, null, "_id DESC");
        try {
            while (c.moveToNext()) {
                out.add(read(c));
            }
        } finally {
            c.close();
        }
        return out;
    }

    private Obs read(Cursor c) {
        Obs o = new Obs();
        o.id = c.getLong(c.getColumnIndexOrThrow("_id"));
        o.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        o.lat = dbl(c, "lat");
        o.lon = dbl(c, "lon");
        o.alt = dbl(c, "alt");
        o.acc = dbl(c, "acc");
        int pi = c.getColumnIndexOrThrow("photo");
        o.photo = c.isNull(pi) ? null : c.getString(pi);
        String raw = c.getString(c.getColumnIndexOrThrow("attrs"));
        try {
            o.attrs = raw == null ? new JSONObject() : new JSONObject(raw);
        } catch (JSONException e) {
            o.attrs = new JSONObject();
        }
        return o;
    }

    private double dbl(Cursor c, String col) {
        int i = c.getColumnIndexOrThrow(col);
        if (c.isNull(i)) {
            return Double.NaN;
        }
        return c.getDouble(i);
    }
}
