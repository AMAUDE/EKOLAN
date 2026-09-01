package org.ekolan.collecte;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** Éditeur du modèle de formulaire : l'utilisateur définit ses propres champs. */
public class FormEditorActivity extends Activity {

    private List<Field> fields;
    private Adapter adapter;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        fields = FormTemplate.load(this);

        LinearLayout root = Ui.screen(this);

        LinearLayout intro = Ui.card(this);
        intro.addView(Ui.label(this, "Champs saisis pour chaque point"));
        intro.addView(Ui.muted(this, "Ajoutez, modifiez ou supprimez les champs selon "
                + "votre enquête. Appuyez sur un champ pour le modifier ou le déplacer. "
                + "Les points déjà enregistrés conservent leurs valeurs."),
                Ui.block(this, 6));
        root.addView(intro);

        Button add = Ui.button(this, "➕   Ajouter un champ", Ui.PRIMARY);
        add.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                editDialog(-1);
            }
        });
        root.addView(add, Ui.block(this, 12));

        Button reset = Ui.ghostButton(this, "↺   Rétablir le modèle par défaut");
        reset.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new AlertDialog.Builder(FormEditorActivity.this)
                        .setTitle("Rétablir le modèle par défaut ?")
                        .setNegativeButton("Annuler", null)
                        .setPositiveButton("Rétablir", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                FormTemplate.reset(FormEditorActivity.this);
                                fields = FormTemplate.load(FormEditorActivity.this);
                                adapter.notifyDataSetChanged();
                            }
                        })
                        .show();
            }
        });
        root.addView(reset, Ui.block(this, 8));

        adapter = new Adapter();
        ListView lv = new ListView(this);
        lv.setDivider(null);
        lv.setDividerHeight(Ui.dp(this, 8));
        lv.setAdapter(adapter);
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                fieldMenu(pos);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        lp.topMargin = Ui.dp(this, 12);
        root.addView(lv, lp);

        setContentView(root);
    }

    private void persist() {
        FormTemplate.save(this, fields);
        adapter.notifyDataSetChanged();
    }

    private void fieldMenu(final int pos) {
        final Field f = fields.get(pos);
        final String[] items = {"Modifier", "Monter", "Descendre", "Supprimer"};
        new AlertDialog.Builder(this)
                .setTitle(f.label)
                .setItems(items, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            editDialog(pos);
                        } else if (which == 1) {
                            if (pos > 0) {
                                fields.add(pos - 1, fields.remove(pos));
                                persist();
                            }
                        } else if (which == 2) {
                            if (pos < fields.size() - 1) {
                                fields.add(pos + 1, fields.remove(pos));
                                persist();
                            }
                        } else {
                            if (fields.size() <= 1) {
                                Toast.makeText(FormEditorActivity.this,
                                        "Le formulaire doit garder au moins un champ.",
                                        Toast.LENGTH_LONG).show();
                                return;
                            }
                            fields.remove(pos);
                            persist();
                        }
                    }
                })
                .show();
    }

    /** pos = -1 pour créer un nouveau champ. */
    private void editDialog(final int pos) {
        final boolean creating = pos < 0;
        final Field f = creating ? new Field() : fields.get(pos);

        LinearLayout box = Ui.column(this);
        int p = Ui.dp(this, 16);
        box.setPadding(p, p, p, p);

        box.addView(Ui.label(this, "Libellé du champ"));
        final EditText label = Ui.input(this, "ex. Nom du village");
        if (!creating) {
            label.setText(f.label);
        }
        box.addView(label, Ui.block(this, 4));

        box.addView(Ui.label(this, "Type"), Ui.block(this, 12));
        final Spinner type = new Spinner(this);
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_item, Field.TYPE_LABELS);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        type.setAdapter(ad);
        int ti = 0;
        for (int i = 0; i < Field.TYPES.length; i++) {
            if (Field.TYPES[i].equals(f.type)) {
                ti = i;
            }
        }
        type.setSelection(ti);
        box.addView(type, Ui.block(this, 4));

        box.addView(Ui.label(this, "Choix possibles (séparés par une virgule)"),
                Ui.block(this, 12));
        final EditText options = Ui.input(this, "ex. École, Santé, Marché");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < f.options.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(f.options.get(i));
        }
        options.setText(sb.toString());
        box.addView(options, Ui.block(this, 4));

        final CheckBox required = new CheckBox(this);
        required.setText("Champ obligatoire");
        required.setTextColor(Ui.TEXT);
        required.setChecked(f.required);
        box.addView(required, Ui.block(this, 12));

        new AlertDialog.Builder(this)
                .setTitle(creating ? "Nouveau champ" : "Modifier le champ")
                .setView(Ui.scroll(this, box))
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Valider", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        String lab = label.getText().toString().trim();
                        if (lab.length() == 0) {
                            Toast.makeText(FormEditorActivity.this,
                                    "Le libellé est obligatoire.", Toast.LENGTH_LONG).show();
                            return;
                        }
                        f.label = lab;
                        f.type = Field.TYPES[type.getSelectedItemPosition()];
                        f.required = required.isChecked();
                        f.options.clear();
                        String raw = options.getText().toString();
                        String[] parts = raw.split(",");
                        for (int i = 0; i < parts.length; i++) {
                            String o = parts[i].trim();
                            if (o.length() > 0) {
                                f.options.add(o);
                            }
                        }
                        if (Field.CHOICE.equals(f.type) && f.options.isEmpty()) {
                            Toast.makeText(FormEditorActivity.this,
                                    "Une liste de choix a besoin d'au moins une option.",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        if (creating) {
                            f.key = FormTemplate.uniqueKey(fields, Field.slug(lab));
                            fields.add(f);
                        }
                        persist();
                    }
                })
                .show();
    }

    private class Adapter extends BaseAdapter {

        public int getCount() {
            return fields.size();
        }

        public Object getItem(int i) {
            return fields.get(i);
        }

        public long getItemId(int i) {
            return i;
        }

        public View getView(int pos, View reuse, ViewGroup parent) {
            Field f = fields.get(pos);
            LinearLayout card = Ui.card(FormEditorActivity.this);

            TextView t = Ui.body(FormEditorActivity.this,
                    (pos + 1) + ". " + f.label + (f.required ? " *" : ""));
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            card.addView(t);

            StringBuilder sb = new StringBuilder();
            sb.append(f.typeLabel()).append(" · clé « ").append(f.key).append(" »");
            if (!f.options.isEmpty()) {
                sb.append("\nChoix : ");
                for (int i = 0; i < f.options.size(); i++) {
                    if (i > 0) {
                        sb.append(", ");
                    }
                    sb.append(f.options.get(i));
                }
            }
            card.addView(Ui.muted(FormEditorActivity.this, sb.toString()),
                    Ui.block(FormEditorActivity.this, 4));
            return card;
        }
    }
}
