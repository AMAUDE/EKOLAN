package org.ekolan.collecte;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

import java.util.List;
import java.util.Locale;

/**
 * Aperçu cartographique sans fond de carte : les points sont dessinés à l'échelle
 * dans leur emprise. Fonctionne totalement hors connexion.
 */
public class OfflineMapView extends View {

    private final List<Obs> points;
    private final List<Field> fields;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);

    public OfflineMapView(Context c, List<Obs> points, List<Field> fields) {
        super(c);
        this.points = points;
        this.fields = fields;
        setBackgroundColor(0xFFEAF0F2);

        fill.setColor(Ui.PRIMARY);
        fill.setStyle(Paint.Style.FILL);
        stroke.setColor(0xFFFFFFFF);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Ui.dp(c, 2));
        grid.setColor(0xFFCBD6DC);
        grid.setStyle(Paint.Style.STROKE);
        grid.setStrokeWidth(Ui.dp(c, 1));
        text.setColor(Ui.TEXT);
        text.setTextSize(Ui.dp(c, 12));
        text.setTypeface(Typeface.DEFAULT_BOLD);
        small.setColor(Ui.MUTED);
        small.setTextSize(Ui.dp(c, 11));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        int pad = Ui.dp(getContext(), 34);

        if (points.isEmpty()) {
            canvas.drawText("Aucun point à afficher.", pad, h / 2f, text);
            return;
        }

        double minLat = 90;
        double maxLat = -90;
        double minLon = 180;
        double maxLon = -180;
        int n = 0;
        for (int i = 0; i < points.size(); i++) {
            Obs o = points.get(i);
            if (!o.hasPosition()) {
                continue;
            }
            n++;
            minLat = Math.min(minLat, o.lat);
            maxLat = Math.max(maxLat, o.lat);
            minLon = Math.min(minLon, o.lon);
            maxLon = Math.max(maxLon, o.lon);
        }
        if (n == 0) {
            canvas.drawText("Aucun point géolocalisé.", pad, h / 2f, text);
            return;
        }

        double spanLat = maxLat - minLat;
        double spanLon = maxLon - minLon;
        if (spanLat < 0.0004) {
            double c = (minLat + maxLat) / 2;
            minLat = c - 0.0002;
            maxLat = c + 0.0002;
            spanLat = maxLat - minLat;
        }
        if (spanLon < 0.0004) {
            double c = (minLon + maxLon) / 2;
            minLon = c - 0.0002;
            maxLon = c + 0.0002;
            spanLon = maxLon - minLon;
        }
        // marge de 8 %
        minLat -= spanLat * 0.08;
        maxLat += spanLat * 0.08;
        minLon -= spanLon * 0.08;
        maxLon += spanLon * 0.08;
        spanLat = maxLat - minLat;
        spanLon = maxLon - minLon;

        float usableW = w - 2f * pad;
        float usableH = h - 2f * pad - Ui.dp(getContext(), 30);

        // grille
        for (int i = 0; i <= 4; i++) {
            float x = pad + usableW * i / 4f;
            float y = pad + usableH * i / 4f;
            canvas.drawLine(x, pad, x, pad + usableH, grid);
            canvas.drawLine(pad, y, pad + usableW, y, grid);
        }
        canvas.drawText(String.format(Locale.US, "%.5f", maxLat), pad, pad - Ui.dp(getContext(), 6), small);
        canvas.drawText(String.format(Locale.US, "%.5f", minLat), pad, pad + usableH + Ui.dp(getContext(), 14), small);
        canvas.drawText(String.format(Locale.US, "%.5f", minLon), pad, pad + usableH + Ui.dp(getContext(), 28), small);
        String maxLonTxt = String.format(Locale.US, "%.5f", maxLon);
        canvas.drawText(maxLonTxt, pad + usableW - small.measureText(maxLonTxt),
                pad + usableH + Ui.dp(getContext(), 28), small);

        float r = Ui.dp(getContext(), 6);
        for (int i = 0; i < points.size(); i++) {
            Obs o = points.get(i);
            if (!o.hasPosition()) {
                continue;
            }
            float x = (float) (pad + (o.lon - minLon) / spanLon * usableW);
            float y = (float) (pad + (maxLat - o.lat) / spanLat * usableH);
            canvas.drawCircle(x, y, r, fill);
            canvas.drawCircle(x, y, r, stroke);
            String lab = o.titleFor(fields);
            if (lab.length() > 18) {
                lab = lab.substring(0, 17) + "…";
            }
            canvas.drawText(lab, x + r + Ui.dp(getContext(), 4), y + r / 2, small);
        }

        // barre d'échelle approximative (1° de longitude ≈ 111,32 km * cos(lat))
        double midLat = (minLat + maxLat) / 2;
        double metersPerPx = spanLon * 111320 * Math.cos(Math.toRadians(midLat)) / usableW;
        double target = metersPerPx * usableW / 4;
        double niceValue = nice(target);
        float barPx = (float) (niceValue / metersPerPx);
        float by = h - Ui.dp(getContext(), 14);
        Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
        bar.setColor(Ui.TEXT);
        bar.setStrokeWidth(Ui.dp(getContext(), 3));
        canvas.drawLine(pad, by, pad + barPx, by, bar);
        String label = niceValue >= 1000
                ? String.format(Locale.FRANCE, "%.0f km", niceValue / 1000)
                : String.format(Locale.FRANCE, "%.0f m", niceValue);
        canvas.drawText(label, pad + barPx + Ui.dp(getContext(), 6), by + Ui.dp(getContext(), 4), small);

        String note = n + " point(s) · vue hors connexion (sans fond de carte)";
        canvas.drawText(note, pad, Ui.dp(getContext(), 16), text);
        text.setColor(Ui.TEXT);
        grid.setColor(Color.parseColor("#CBD6DC"));
    }

    private double nice(double v) {
        if (v <= 0) {
            return 100;
        }
        double exp = Math.floor(Math.log10(v));
        double base = Math.pow(10, exp);
        double f = v / base;
        double m;
        if (f < 1.5) {
            m = 1;
        } else if (f < 3) {
            m = 2;
        } else if (f < 7) {
            m = 5;
        } else {
            m = 10;
        }
        return m * base;
    }
}
