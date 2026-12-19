package net.basov.whatcoloristhis;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import net.basov.whatcoloristhis.ColorHistory.ColorEntry;

import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;

final class HistoryDialog extends ArrayAdapter<ColorEntry> {
    private final MainActivity activity;
    private final ColorHistory historyStore;
    private final List<ColorEntry> history;
    private AlertDialog dialog;

    HistoryDialog(MainActivity activity, ColorHistory historyStore, List<ColorEntry> history) {
        super(activity, 0, history);
        this.activity = activity;
        this.historyStore = historyStore;
        this.history = history;
    }

    void show() {
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout actionBar = new LinearLayout(activity);
        actionBar.setOrientation(LinearLayout.HORIZONTAL);
        actionBar.setPadding(activity.dp(12), activity.dp(8), activity.dp(12), activity.dp(4));
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);

        Button exportBtn = new Button(activity);
        exportBtn.setText("Export JSON");
        actionBar.addView(exportBtn, btnLp);

        Button importBtn = new Button(activity);
        importBtn.setText("Import JSON");
        actionBar.addView(importBtn, btnLp);
        root.addView(actionBar);

        ListView listView = new ListView(activity);
        listView.setAdapter(this);
        root.addView(listView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        dialog = new AlertDialog.Builder(activity)
                .setTitle(title())
                .setView(root)
                .setNegativeButton("Close", null)
                .setNeutralButton("Clear", (d, w) -> {
                    historyStore.save(new ArrayList<>());
                    Toast.makeText(activity, "History cleared", Toast.LENGTH_SHORT).show();
                })
                .create();

        exportBtn.setOnClickListener(v -> exportHistoryToClipboard());
        importBtn.setOnClickListener(v -> importHistoryFromClipboard());
        listView.setOnItemClickListener((parent, view, position, id) -> {
            activity.copyColorToClipboard(history.get(position).color);
            dialog.dismiss();
        });
        listView.setOnItemLongClickListener((parent, view, position, id) -> {
            showActions(position);
            return true;
        });
        dialog.show();
    }

    private String title() {
        return "Captured Colors (" + history.size() + ")";
    }

    private void refresh() {
        notifyDataSetChanged();
        dialog.setTitle(title());
    }

    private void saveChanges() {
        historyStore.save(history);
        refresh();
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewGroup row = convertView == null ? createRow() : (ViewGroup) convertView;
        View swatch = row.getChildAt(0);
        ViewGroup textCol = (ViewGroup) row.getChildAt(1);
        TextView name = (TextView) textCol.getChildAt(0);
        TextView meta = (TextView) textCol.getChildAt(1);

        ColorEntry entry = getItem(position);
        swatch.setBackgroundColor(entry.color);
        name.setText(entry.name);
        meta.setText(ColorUtils.hex(entry.color) + "  " + ColorUtils.rgb(entry.color)
                + "\n" + ColorHistory.formatTimestamp(entry.timestamp) + (entry.wb == null ? "" : "  WB"));
        return row;
    }

    private LinearLayout createRow() {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(activity.dp(16), activity.dp(10), activity.dp(16), activity.dp(10));

        LinearLayout.LayoutParams swatch = new LinearLayout.LayoutParams(activity.dp(40), activity.dp(40));
        swatch.setMarginEnd(activity.dp(12));
        row.addView(new View(activity), swatch);

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView name = new TextView(activity);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setTextSize(15f);
        textCol.addView(name);

        TextView meta = new TextView(activity);
        meta.setTypeface(Typeface.MONOSPACE);
        meta.setTextSize(12f);
        textCol.addView(meta);

        row.addView(textCol);
        return row;
    }

    private void showActions(int position) {
        ColorEntry entry = history.get(position);
        String hex = ColorUtils.hex(entry.color);
        String[] actions = {"Edit (HSL / RGB)", "Rename", "Details", "Export item", "Share", "Delete"};
        new AlertDialog.Builder(activity)
                .setTitle(entry.name + " (" + hex + ")")
                .setItems(actions, (d, which) -> {
                    if (which == 0) {
                        new ColorEditorDialog(activity).show(entry, history, historyStore, this::refresh);
                    } else if (which == 1) {
                        rename(entry);
                    } else if (which == 2) {
                        new AlertDialog.Builder(activity).setTitle(entry.name)
                                .setMessage(details(entry)).setPositiveButton("Close", null).show();
                    } else if (which == 3 || which == 4) {
                        sendItem(entry, which == 4);
                    } else if (which == 5) {
                        confirmDelete(position, entry.name, hex);
                    }
                })
                .show();
    }

    void showItemActions() {
        new AlertDialog.Builder(activity).setTitle("History item")
                .setItems(new String[]{"Export to clipboard", "Share", "Import from clipboard"}, (d, i) -> {
                    if (i == 2) {
                        importItem();
                    } else if (history.isEmpty()) {
                        Toast.makeText(activity, "History is empty", Toast.LENGTH_SHORT).show();
                    } else {
                        new AlertDialog.Builder(activity).setTitle("Select a color")
                                .setAdapter(this, (picker, row) -> sendItem(getItem(row), i == 1))
                                .setNegativeButton("Cancel", null).show();
                    }
                }).show();
    }

    private void sendItem(ColorEntry entry, boolean share) {
        try {
            String block = ColorHistory.exportItem(entry);
            if (share) {
                Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, block);
                activity.startActivity(Intent.createChooser(send, "Share measurement"));
            } else {
                activity.getSystemService(ClipboardManager.class)
                        .setPrimaryClip(ClipData.newPlainText("WhatColorIsThis", block));
                Toast.makeText(activity, "Measurement copied", Toast.LENGTH_SHORT).show();
            }
        } catch (ActivityNotFoundException | JSONException | SecurityException e) {
            Toast.makeText(activity, "Cannot export measurement", Toast.LENGTH_LONG).show();
        }
    }

    private void importItem() {
        ClipData clip = activity.getSystemService(ClipboardManager.class).getPrimaryClip();
        CharSequence text = clip == null || clip.getItemCount() == 0 ? null : clip.getItemAt(0).getText();
        if (text == null) {
            Toast.makeText(activity, "Clipboard has no text", Toast.LENGTH_SHORT).show();
            return;
        }
        ColorEntry entry;
        try {
            entry = ColorHistory.importItem(text.toString());
        } catch (JSONException | IllegalArgumentException e) {
            Toast.makeText(activity, "Copy one WhatColorIsThis block or JSON object",
                    Toast.LENGTH_LONG).show();
            return;
        }
        String warning = history.size() >= ColorHistory.LIMIT ? "\n\nThis removes the last item." : "";
        new AlertDialog.Builder(activity).setTitle("Import color?")
                .setMessage(entry.name + "\n" + details(entry) + warning)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Import", (d, i) -> {
                    ColorHistory.prepend(history, entry);
                    historyStore.save(history);
                    Toast.makeText(activity, "Imported " + ColorUtils.hex(entry.color),
                            Toast.LENGTH_SHORT).show();
                }).show();
    }

    static String details(ColorEntry e) {
        String text = ColorUtils.hex(e.color) + "  " + ColorUtils.rgb(e.color)
                + "\n" + ColorHistory.formatTimestamp(e.timestamp);
        if (e.wb != null) {
            if (e.original != null) {
                int index = java.util.Arrays.asList(ColorHistory.REFERENCES)
                        .indexOf(e.wb.optString("reference"));
                text += "\n\nOriginal " + e.original + "\n" + AppSettings.WB_REFERENCES[index]
                        + "\nReference RGB " + e.wb.optJSONArray("measured");
            }
            text += String.format(java.util.Locale.US, "\nWB  R × %.6f  G × %.6f  B × %.6f",
                    e.wb.optDouble("r"), e.wb.optDouble("g"), e.wb.optDouble("b"));
        }
        if (e.device != null) {
            text += "\n\n" + e.device.optString("manufacturer") + " " + e.device.optString("model")
                    + "\nCamera " + e.device.optString("camera") + " · Torch " + (e.flash ? "on" : "off")
                    + "\nSample " + e.sampleSize + " × " + e.sampleSize + " px"
                    + "\nWhatColorIsThis " + e.appVersion;
        }
        return text;
    }

    private void rename(ColorEntry entry) {
        EditText input = new EditText(activity);
        input.setText(entry.name);
        input.setSelection(entry.name.length());
        new AlertDialog.Builder(activity)
                .setTitle("Rename Color")
                .setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    String name = input.getText().toString().trim();
                    long now = System.currentTimeMillis();
                    entry.name = name.isEmpty() ? ColorHistory.formatTimestamp(now) : name;
                    saveChanges();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDelete(int position, String name, String hex) {
        new AlertDialog.Builder(activity)
                .setTitle("Delete Color")
                .setMessage("Remove \"" + name + "\" (" + hex + ") from history?")
                .setPositiveButton("Delete", (d, w) -> {
                    history.remove(position);
                    saveChanges();
                    Toast.makeText(activity, "Deleted " + hex, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    static void showReadError(MainActivity activity, ColorHistory historyStore, String raw) {
        new AlertDialog.Builder(activity)
                .setTitle("Cannot read color history")
                .setMessage("Your saved data is unchanged. Copy it and paste it into a file "
                        + "before resetting history.")
                .setPositiveButton("Copy data", (dialog, which) -> {
                    ClipboardManager clipboard = activity.getSystemService(ClipboardManager.class);
                    clipboard.setPrimaryClip(ClipData.newPlainText("Saved color history", raw));
                })
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Reset…", (dialog, which) -> new AlertDialog.Builder(activity)
                        .setTitle("Reset color history?")
                        .setMessage("This permanently deletes all saved colors.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Reset", (confirm, action) ->
                                historyStore.reset())
                        .show())
                .show();
    }

    private void exportHistoryToClipboard() {
        if (history.isEmpty()) {
            Toast.makeText(activity, "History is empty", Toast.LENGTH_SHORT).show();
            return;
        }
        String json = ColorHistory.toJson(history);
        ClipboardManager cb = activity.getSystemService(ClipboardManager.class);
        cb.setPrimaryClip(ClipData.newPlainText("ColorHistoryJSON", json));
        Toast.makeText(activity, "Exported " + history.size() + " colors to clipboard", Toast.LENGTH_SHORT).show();
    }

    private void importHistoryFromClipboard() {
        ClipboardManager cb = activity.getSystemService(ClipboardManager.class);
        ClipData clip = cb == null ? null : cb.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            Toast.makeText(activity, "Clipboard is empty", Toast.LENGTH_SHORT).show();
            return;
        }
        CharSequence text = clip.getItemAt(0).coerceToText(activity);
        if (text == null) {
            Toast.makeText(activity, "Clipboard has no text", Toast.LENGTH_SHORT).show();
            return;
        }

        List<ColorEntry> imported;
        try {
            imported = ColorHistory.fromJson(text.toString().trim());
        } catch (JSONException | IllegalArgumentException e) {
            Toast.makeText(activity, "Invalid color history in clipboard", Toast.LENGTH_SHORT).show();
            return;
        }
        if (imported.isEmpty()) {
            Toast.makeText(activity, "No colors found in JSON", Toast.LENGTH_SHORT).show();
            return;
        }

        int replaceCount = Math.min(ColorHistory.LIMIT, imported.size());
        int mergeCount = Math.min(Math.max(0, ColorHistory.LIMIT - history.size()), imported.size());
        String message = "Clipboard entries: " + imported.size() + "\nHistory limit: " + ColorHistory.LIMIT;
        AlertDialog.Builder prompt = new AlertDialog.Builder(activity)
                .setTitle("Import colors?")
                .setNegativeButton("Cancel", null);

        if (history.isEmpty()) {
            message += "\n\nImport the first " + replaceCount + " entries.";
            prompt.setPositiveButton("Import", (d, w) ->
                    applyImport(imported, replaceCount, false));
        } else {
            if (mergeCount > 0) {
                message += "\n\nMerge adds the first " + mergeCount + " and keeps all saved colors.";
                prompt.setPositiveButton("Merge", (d, w) ->
                        applyImport(imported, mergeCount, false));
            } else {
                message += "\n\nHistory is full. Remove entries before merging.";
            }
            message += "\n\nReplace deletes all " + history.size()
                    + " saved entries and imports the first " + replaceCount + ".";
            prompt.setNeutralButton("Replace", (d, w) ->
                    applyImport(imported, replaceCount, true));
        }
        prompt.setMessage(message).show();
    }

    private void applyImport(List<ColorEntry> imported, int count, boolean replace) {
        if (replace) history.clear();
        history.addAll(0, imported.subList(0, count));
        saveChanges();
        Toast.makeText(activity, "Colors imported: " + count, Toast.LENGTH_SHORT).show();
    }
}
