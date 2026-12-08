package app.batchuninstall;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckedTextView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private static final int REQ_SHIZUKU = 1;
    private final List<ApplicationInfo> apps = new ArrayList<>();
    private final List<ApplicationInfo> shown = new ArrayList<>();
    private final Map<String, String> labels = new HashMap<>();
    private final Set<String> selected = new LinkedHashSet<>();
    private EditText search;
    private PackageManager pm;
    private Button go;
    private BaseAdapter adapter;

    private final Shizuku.OnRequestPermissionResultListener permListener = (code, result) -> {
        if (code == REQ_SHIZUKU && result == PackageManager.PERMISSION_GRANTED) start();
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        pm = getPackageManager();
        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 0);
        Shizuku.addRequestPermissionResultListener(permListener);

        ListView list = new ListView(this);
        adapter = new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int i) { return shown.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View v, ViewGroup parent) {
                CheckedTextView row = (CheckedTextView) (v != null ? v : getLayoutInflater()
                        .inflate(android.R.layout.simple_list_item_multiple_choice, parent, false));
                ApplicationInfo a = shown.get(i);
                row.setText(labels.get(a.packageName) + "\n" + a.packageName);
                Drawable icon = a.loadIcon(pm);
                int s = (int) (40 * getResources().getDisplayMetrics().density);
                icon.setBounds(0, 0, s, s);
                row.setCompoundDrawablesRelative(icon, null, row.getCompoundDrawablesRelative()[2], null);
                row.setCompoundDrawablePadding(s / 3);
                row.setChecked(selected.contains(a.packageName));
                return row;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, i, id) -> {
            String pkg = shown.get(i).packageName;
            if (!selected.remove(pkg)) selected.add(pkg);
            adapter.notifyDataSetChanged();
            updateButton();
        });

        search = new EditText(this);
        search.setHint("搜尋 App 名稱或套件名");
        search.setSingleLine(true);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) {}
            public void afterTextChanged(Editable e) { filter(); }
        });

        go = new Button(this);
        go.setOnClickListener(v -> confirm());
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.addView(search, new LinearLayout.LayoutParams(-1, -2));
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(go, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        apps.clear();
        labels.clear();
        for (ApplicationInfo a : pm.getInstalledApplications(0)) {
            if ((a.flags & ApplicationInfo.FLAG_SYSTEM) == 0 && !a.packageName.equals(getPackageName())) {
                apps.add(a);
                labels.put(a.packageName, a.loadLabel(pm).toString());
            }
        }
        apps.sort((x, y) -> labels.get(x.packageName).compareToIgnoreCase(labels.get(y.packageName)));
        Set<String> installed = new LinkedHashSet<>();
        for (ApplicationInfo a : apps) installed.add(a.packageName);
        selected.retainAll(installed); // 已移除的從選取中拿掉
        filter();
        updateButton();
    }

    /** 依搜尋字過濾清單；已勾選的項目不受影響，清掉搜尋字就會再出現。 */
    private void filter() {
        String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for (ApplicationInfo a : apps) {
            if (labels.get(a.packageName).toLowerCase(Locale.ROOT).contains(q) || a.packageName.contains(q)) shown.add(a);
        }
        adapter.notifyDataSetChanged();
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permListener);
        super.onDestroy();
    }

    private void updateButton() {
        go.setText("解除安裝已選的 " + selected.size() + " 個 App");
        go.setEnabled(!selected.isEmpty());
    }

    private void confirm() {
        new AlertDialog.Builder(this)
                .setTitle("確定解除安裝 " + selected.size() + " 個 App？")
                .setMessage("開始後會在背景自動移除，App 資料一併刪除，無法復原。")
                .setPositiveButton("開始", (d, w) -> ensureShizuku())
                .setNegativeButton("取消", null)
                .show();
    }

    private void ensureShizuku() {
        if (!Shizuku.pingBinder()) {
            new AlertDialog.Builder(this)
                    .setTitle("Shizuku 未啟動")
                    .setMessage("背景自動解除安裝需要 Shizuku。\n請先安裝 Shizuku，在裡面用「無線偵錯」啟動服務後再回來按一次。")
                    .setPositiveButton("知道了", null)
                    .show();
        } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            start();
        } else {
            Shizuku.requestPermission(REQ_SHIZUKU);
        }
    }

    private void start() {
        startForegroundService(new Intent(this, UninstallService.class)
                .putExtra(UninstallService.EXTRA_PKGS, selected.toArray(new String[0])));
        selected.clear();
        updateButton();
        adapter.notifyDataSetChanged();
        new AlertDialog.Builder(this)
                .setMessage("已開始在背景解除安裝，進度看通知列。可以離開這個畫面。")
                .setPositiveButton("好", null)
                .show();
    }
}
