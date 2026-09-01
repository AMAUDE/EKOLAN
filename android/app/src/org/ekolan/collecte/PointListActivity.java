package org.ekolan.collecte;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Liste des points collectés, avec accès à la fiche de chaque point. */
public class PointListActivity extends Activity {

    private static final int REQ_EDIT = 30;
    private static final int MENU_DELETE_ALL = 1;

    private List<Obs> data = new ArrayList<Obs>();
    private List<Field> fields;
    private Adapter adapter;
    private TextView empty;
    private TextView countView;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        fields = FormTemplate.load(this);

        LinearLayout root = Ui.screen(this);

        countView = Ui.body(this, "");
        root.addView(countView);

        Button add = Ui.button(this, "➕   Nouveau point", Ui.PRIMARY);
        add.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivityForResult(new Intent(PointListActivity.this,
                        CaptureActivity.class), REQ_EDIT);
            }
        });
        root.addView(add, Ui.block(this, 10));

        empty = Ui.muted(this, "Aucun point pour l'instant.\n"
                + "Appuyez sur « Nouveau point » pour démarrer la collecte.");
        empty.setLayoutParams(Ui.block(this, 16));
        root.addView(empty);

        adapter = new Adapter();
        ListView lv = new ListView(this);
        lv.setDivider(null);
        lv.setDividerHeight(Ui.dp(this, 8));
        lv.setAdapter(adapter);
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parent, View v, int pos, long id) {
                Obs o = data.get(pos);
                Intent i = new Intent(PointListActivity.this, CaptureActivity.class);
                i.putExtra(CaptureActivity.EXTRA_ID, o.id);
                startActivityForResult(i, REQ_EDIT);
            }
        });
        lv.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            public boolean onItemLongClick(AdapterView<?> parent, View v, int pos, long id) {
                confirmDelete(data.get(pos));
                return true;
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        lp.topMargin = Ui.dp(this, 12);
        root.addView(lv, lp);

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent d) {
        super.onActivityResult(req, res, d);
        reload();
    }

    private void reload() {
        fields = FormTemplate.load(this);
        data = Store.get(this).all();
        adapter.notifyDataSetChanged();
        int n = data.size();
        countView.setText(n + (n == 1 ? " point enregistré" : " points enregistrés")
                + "\nAppui long sur une ligne pour supprimer.");
        empty.setVisibility(n == 0 ? View.VISIBLE : View.GONE);
    }

    private void confirmDelete(final Obs o) {
        new AlertDialog.Builder(this)
                .setTitle("Supprimer « " + o.titleFor(fields) + " » ?")
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Supprimer", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        Store.get(PointListActivity.this).delete(o.id);
                        reload();
                    }
                })
                .show();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(Menu.NONE, MENU_DELETE_ALL, Menu.NONE, "Tout supprimer");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == MENU_DELETE_ALL) {
            if (data.isEmpty()) {
                Toast.makeText(this, "Rien à supprimer.", Toast.LENGTH_SHORT).show();
                return true;
            }
            new AlertDialog.Builder(this)
                    .setTitle("Supprimer les " + data.size() + " points ?")
                    .setMessage("Pensez à exporter vos données avant. Action définitive.")
                    .setNegativeButton("Annuler", null)
                    .setPositiveButton("Tout supprimer", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) {
                            Store.get(PointListActivity.this).deleteAll();
                            reload();
                        }
                    })
                    .show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private class Adapter extends BaseAdapter {

        public int getCount() {
            return data.size();
        }

        public Object getItem(int i) {
            return data.get(i);
        }

        public long getItemId(int i) {
            return data.get(i).id;
        }

        public View getView(int pos, View reuse, ViewGroup parent) {
            Obs o = data.get(pos);
            LinearLayout card = Ui.card(PointListActivity.this);

            TextView t = Ui.body(PointListActivity.this, o.titleFor(fields));
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            card.addView(t);

            TextView c = Ui.body(PointListActivity.this, o.coordText());
            c.setTypeface(Typeface.MONOSPACE);
            c.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            c.setTextColor(Ui.PRIMARY_DARK);
            card.addView(c, Ui.block(PointListActivity.this, 4));

            StringBuilder meta = new StringBuilder();
            meta.append("#").append(o.id).append(" · ").append(o.dateText());
            if (!Double.isNaN(o.acc)) {
                meta.append(" · ±").append(String.format(Locale.FRANCE, "%.0f m", o.acc));
            }
            if (o.photo != null) {
                meta.append(" · 📷");
            }
            for (int i = 1; i < fields.size() && i < 3; i++) {
                String v = o.attr(fields.get(i).key);
                if (v != null && v.length() > 0) {
                    meta.append("\n").append(fields.get(i).label).append(" : ").append(v);
                }
            }
            card.addView(Ui.muted(PointListActivity.this, meta.toString()),
                    Ui.block(PointListActivity.this, 4));
            return card;
        }
    }
}
