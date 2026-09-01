package org.ekolan.collecte;

import android.app.Activity;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.webkit.WebSettings;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Carte des points : fond OpenStreetMap si le réseau est disponible, sinon vue locale. */
public class MapActivity extends Activity {

    private FrameLayout container;
    private TextView note;
    private List<Obs> points;
    private List<Field> fields;
    private boolean online;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        points = Store.get(this).all();
        fields = FormTemplate.load(this);

        LinearLayout root = Ui.screen(this);

        LinearLayout row = Ui.row(this);
        Button on = Ui.ghostButton(this, "🌍  Fond OpenStreetMap");
        on.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                online = true;
                render();
            }
        });
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        half.rightMargin = Ui.dp(this, 6);
        row.addView(on, half);

        Button off = Ui.ghostButton(this, "📴  Vue hors connexion");
        off.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                online = false;
                render();
            }
        });
        row.addView(off, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(row);

        note = Ui.muted(this, "");
        root.addView(note, Ui.block(this, 8));

        container = new FrameLayout(this);
        container.setBackgroundColor(0xFFEAF0F2);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        lp.topMargin = Ui.dp(this, 8);
        root.addView(container, lp);

        setContentView(root);

        online = hasNetwork();
        render();
    }

    private boolean hasNetwork() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm == null) {
                return false;
            }
            NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Exception e) {
            return false;
        }
    }

    private void render() {
        container.removeAllViews();
        int n = points.size();
        if (online) {
            note.setText(n + " point(s) · fond de carte OpenStreetMap (nécessite une connexion)");
            WebView web = new WebView(this);
            WebSettings s = web.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            s.setBuiltInZoomControls(true);
            s.setDisplayZoomControls(false);
            web.loadDataWithBaseURL("https://ekolan.local/", html(),
                    "text/html", "UTF-8", null);
            container.addView(web, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            note.setText(n + " point(s) · vue locale, aucun réseau requis");
            container.addView(new OfflineMapView(this, points, fields),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
        }
    }

    private String html() {
        String data = Exporter.geojson(points, fields).replace("</", "<\\/");
        StringBuilder h = new StringBuilder();
        h.append("<!doctype html><html><head><meta charset=\"utf-8\">");
        h.append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">");
        h.append("<link rel=\"stylesheet\" href=\"https://cdnjs.cloudflare.com/ajax/libs/")
                .append("leaflet/1.9.4/leaflet.min.css\">");
        h.append("<script src=\"https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/")
                .append("leaflet.min.js\"></script>");
        h.append("<style>html,body,#map{height:100%;margin:0;background:#eaf0f2}");
        h.append(".msg{font:14px sans-serif;padding:16px;color:#16202a}</style>");
        h.append("</head><body><div id=\"map\"></div><script>");
        h.append("var data=").append(data).append(";");
        h.append("if(typeof L==='undefined'){");
        h.append("document.getElementById('map').innerHTML='<div class=\\\"msg\\\">");
        h.append("Fond de carte indisponible (pas de connexion Internet).<br>");
        h.append("Utilisez le bouton « Vue hors connexion ».</div>';}else{");
        h.append("var map=L.map('map');");
        h.append("L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',");
        h.append("{maxZoom:19,attribution:'© OpenStreetMap'}).addTo(map);");
        h.append("var g=L.geoJSON(data,{pointToLayer:function(f,ll){");
        h.append("return L.circleMarker(ll,{radius:8,color:'#ffffff',weight:2,");
        h.append("fillColor:'#0F6E4F',fillOpacity:0.9});},");
        h.append("onEachFeature:function(f,l){var p=f.properties||{};var s='';");
        h.append("for(var k in p){if(p[k]===''||p[k]==null)continue;");
        h.append("s+='<b>'+k+'</b> : '+String(p[k])+'<br>';}");
        h.append("l.bindPopup(s||'point');}}).addTo(map);");
        h.append("try{var b=g.getBounds();if(b.isValid()){map.fitBounds(b.pad(0.25));}");
        h.append("else{map.setView([0,0],2);}}catch(e){map.setView([0,0],2);}");
        h.append("if(map.getZoom()>17){map.setZoom(17);}}");
        h.append("</script></body></html>");
        return h.toString();
    }
}
