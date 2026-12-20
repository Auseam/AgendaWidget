package io.github.auseam.agendawidget;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int READ_CALENDAR = 1;
    private static final int[] RANGES = {7, 14, 30, 60, 90, 180, 366, 730};
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private Boolean shownPermission;
    private LinearLayout contentSettings;
    private LinearLayout styleSettings;
    private CheckBox[] kinds;
    private Spinner agendaRange, importantRange, pin, dateFormat, clockFormat;
    private CheckBox showDate, showCountdown, showType;
    private SeekBar headerSize, titleSize, dateSize, countdownSize, rowGap, maxRows;
    private final List<Long> pinIds = new ArrayList<>();

    @Override protected void onResume() {
        super.onResume();
        boolean granted = canRead();
        if (shownPermission == null || shownPermission != granted) render(granted);
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == READ_CALENDAR) {
            render(canRead());
        }
    }

    @Override protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    private void render(boolean granted) {
        shownPermission = granted;
        LinearLayout screen = column();
        screen.setPadding(dp(20), dp(16), dp(20), dp(12));
        TextView heading = new TextView(this);
        heading.setText("透明日程");
        heading.setTextSize(22);
        heading.setAccessibilityHeading(true);
        screen.addView(heading);
        setContentView(screen);

        if (!granted) {
            // Replace cached event text on the launcher after access is revoked.
            AgendaWidget.refreshAll(this);
            TextView instruction = new TextView(this);
            instruction.setText("允许读取日历后，桌面才能显示日程。");
            screen.addView(instruction);
            boolean settings = getPreferences(MODE_PRIVATE).getBoolean("requested", false)
                    && !shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR);
            Button permission = button(settings ? "打开权限设置" : "允许读取日历");
            permission.setOnClickListener(view -> {
                if (settings) {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", getPackageName(), null)));
                } else {
                    getPreferences(MODE_PRIVATE).edit().putBoolean("requested", true).apply();
                    requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, READ_CALENDAR);
                }
            });
            screen.addView(permission);
            return;
        }

        WidgetSettings current = WidgetSettings.read(this);
        LinearLayout tabs = new LinearLayout(this);
        Button content = button("内容");
        Button style = button("样式");
        tabs.addView(content, new LinearLayout.LayoutParams(0, -2, 1));
        tabs.addView(style, new LinearLayout.LayoutParams(0, -2, 1));
        screen.addView(tabs);
        ScrollView scroll = new ScrollView(this);
        LinearLayout groups = column();
        contentSettings = column();
        styleSettings = column();
        groups.addView(contentSettings);
        groups.addView(styleSettings);
        scroll.addView(groups);
        screen.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        content.setOnClickListener(view -> showTab(true, scroll, content, style));
        style.setOnClickListener(view -> showTab(false, scroll, content, style));

        addContentSettings(current);
        addStyleSettings(current);
        showTab(true, scroll, content, style);
        Button save = button("应用到桌面");
        save.setOnClickListener(view -> save());
        screen.addView(save);
        AgendaWidget.refreshAll(this);
    }

    private void addContentSettings(WidgetSettings settings) {
        addSection(contentSettings, "显示内容");
        CalendarSource.Kind[] types = CalendarSource.Kind.values();
        kinds = new CheckBox[types.length];
        for (CalendarSource.Kind type : types) {
            kinds[type.ordinal()] = checkbox(contentSettings, type.label,
                    (settings.kinds() & type.bit()) != 0);
        }
        String[] numbers = new String[RANGES.length];
        for (int i = 0; i < numbers.length; i++) numbers[i] = RANGES[i] + " 天";
        agendaRange = choice(contentSettings, "普通日程的显示范围", numbers, rangeIndex(settings.agendaDays()));
        importantRange = choice(contentSettings, "重要日期的显示范围", numbers, rangeIndex(settings.importantDays()));
        pin = choice(contentSettings, "置顶一个重要日期（未来两年内）", new String[]{"不置顶"}, 0);
        populateImportantDates(settings.pinnedId());
        maxRows = slider(contentSettings, "最大显示行数", 1, 8, settings.maxRows(), "");
    }

    private void addStyleSettings(WidgetSettings settings) {
        addSection(styleSettings, "字号和间距");
        headerSize = slider(styleSettings, "顶部标题", 10, 26, settings.headerSp(), " sp");
        titleSize = slider(styleSettings, "事项标题", 10, 28, settings.titleSp(), " sp");
        dateSize = slider(styleSettings, "日期和时间", 8, 24, settings.dateSp(), " sp");
        countdownSize = slider(styleSettings, "右侧倒数字样", 8, 24, settings.countdownSp(), " sp");
        rowGap = slider(styleSettings, "条目间距", 0, 16, settings.rowGapDp(), " dp");
        addSection(styleSettings, "日期和时间");
        showDate = checkbox(styleSettings, "显示日期", settings.showDate());
        showCountdown = checkbox(styleSettings, "显示右侧倒数", settings.showCountdown());
        showType = checkbox(styleSettings, "显示生日、纪念日等类型", settings.showType());
        dateFormat = choice(styleSettings, "日期格式",
                new String[]{"11.28", "2026.11.28", "11月28日 周六"}, settings.dateFormat());
        clockFormat = choice(styleSettings, "时间格式",
                new String[]{"跟随系统", "24 小时制", "12 小时制", "仅显示日期"}, settings.clockFormat());
    }

    private void populateImportantDates(long previous) {
        pinIds.clear();
        pinIds.add(-1L);
        if (previous >= 0) {
            pinIds.add(previous);
            setChoices(pin, new String[]{"不置顶", "已选日期"}, 1);
        }
        Spinner destination = pin;
        worker.execute(() -> {
            ZoneId zone = ZoneId.systemDefault();
            List<CalendarSource.Entry> dates;
            try {
                dates = CalendarSource.importantDates(this, LocalDate.now(zone), zone);
            } catch (RuntimeException unavailable) {
                return;
            }
            List<CalendarSource.Entry> choices = dates;
            runOnUiThread(() -> {
                if (isDestroyed() || pin != destination || !canRead()) return;
                int before = pin.getSelectedItemPosition();
                long selectedId = before >= 0 && before < pinIds.size() ? pinIds.get(before) : previous;
                List<String> names = new ArrayList<>();
                names.add("不置顶");
                pinIds.clear();
                pinIds.add(-1L);
                for (CalendarSource.Entry entry : choices) {
                    names.add(entry.title() + " · " + entry.day());
                    pinIds.add(entry.id());
                }
                if (selectedId >= 0 && !pinIds.contains(selectedId)) {
                    pinIds.add(selectedId);
                    names.add("已选日期暂不可见");
                }
                setChoices(pin, names.toArray(new String[0]), Math.max(0, pinIds.indexOf(selectedId)));
            });
        });
    }

    private void save() {
        int mask = 0;
        for (CalendarSource.Kind type : CalendarSource.Kind.values()) {
            if (kinds[type.ordinal()].isChecked()) mask |= type.bit();
        }
        int selection = pin.getSelectedItemPosition();
        long pinned = selection >= 0 && selection < pinIds.size() ? pinIds.get(selection) : -1;
        if (mask == 0 && pinned < 0) {
            Toast.makeText(this, "至少选择一种内容或一个置顶日期", Toast.LENGTH_SHORT).show();
            return;
        }
        WidgetSettings settings = new WidgetSettings(
                mask, RANGES[agendaRange.getSelectedItemPosition()],
                RANGES[importantRange.getSelectedItemPosition()], pinned,
                dateFormat.getSelectedItemPosition(), clockFormat.getSelectedItemPosition(),
                showDate.isChecked(), showCountdown.isChecked(), showType.isChecked(),
                value(headerSize), value(titleSize), value(dateSize), value(countdownSize),
                value(rowGap), value(maxRows));
        settings.save(this);
        AgendaWidget.refreshAll(this);
        Toast.makeText(this, "设置已应用", Toast.LENGTH_SHORT).show();
    }

    private void showTab(boolean showContent, ScrollView scroll, Button content, Button style) {
        contentSettings.setVisibility(showContent ? View.VISIBLE : View.GONE);
        styleSettings.setVisibility(showContent ? View.GONE : View.VISIBLE);
        content.setEnabled(!showContent);
        style.setEnabled(showContent);
        scroll.scrollTo(0, 0);
    }

    private Spinner choice(LinearLayout group, String title, String[] choices, int selected) {
        Spinner spinner = new Spinner(this);
        spinner.setId(View.generateViewId());
        spinner.setContentDescription(title);
        TextView name = label(title);
        name.setLabelFor(spinner.getId());
        group.addView(name);
        group.addView(spinner, new LinearLayout.LayoutParams(-1, dp(48)));
        setChoices(spinner, choices, selected);
        return spinner;
    }

    private void setChoices(Spinner spinner, String[] choices, int selected) {
        ArrayAdapter<String> items = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, choices);
        items.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(items);
        spinner.setSelection(Math.max(0, Math.min(selected, choices.length - 1)));
    }

    private SeekBar slider(LinearLayout group, String title, int min, int max, int initial, String unit) {
        SeekBar bar = new SeekBar(this);
        bar.setId(View.generateViewId());
        bar.setContentDescription(title);
        bar.setMin(min);
        bar.setMax(max);
        bar.setProgress(initial);
        TextView name = label(title + "     " + initial + unit);
        name.setLabelFor(bar.getId());
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar source, int value, boolean fromUser) {
                name.setText(title + "     " + value + unit);
            }
            @Override public void onStartTrackingTouch(SeekBar source) {}
            @Override public void onStopTrackingTouch(SeekBar source) {}
        });
        group.addView(name);
        group.addView(bar, new LinearLayout.LayoutParams(-1, dp(38)));
        return bar;
    }

    private CheckBox checkbox(ViewGroup group, String name, boolean checked) {
        CheckBox box = new CheckBox(this);
        box.setText(name);
        box.setChecked(checked);
        group.addView(box);
        return box;
    }

    private void addSection(LinearLayout group, String title) {
        TextView name = label(title);
        name.setTextSize(18);
        name.setAccessibilityHeading(true);
        name.setPadding(0, dp(14), 0, dp(6));
        group.addView(name);
    }

    private TextView label(String title) {
        TextView label = new TextView(this);
        label.setText(title);
        label.setTextSize(15);
        return label;
    }

    private Button button(String text) {
        Button result = new Button(this);
        result.setText(text);
        return result;
    }

    private LinearLayout column() {
        LinearLayout result = new LinearLayout(this);
        result.setOrientation(LinearLayout.VERTICAL);
        return result;
    }

    private static int rangeIndex(int days) {
        for (int i = 0; i < RANGES.length; i++) if (RANGES[i] == days) return i;
        return 3;
    }

    private static int value(SeekBar bar) {
        return bar.getProgress();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private boolean canRead() {
        return checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED;
    }
}
