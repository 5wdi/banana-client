package com.bananaos.screen;

import com.bananaos.BananaOs;
import com.bananaos.Ui;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.WeekFields;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** The calendar behind the clock. */
final class CalendarFlyout {
	private static final float WIDTH = 334;
	private static final float HEIGHT = 384;
	private static final float CELL = 42;
	private static final DateTimeFormatter TODAY = DateTimeFormatter.ofPattern("EEEE, MMMM d");
	private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy");

	private final DesktopScreen desktop;
	private YearMonth month = YearMonth.now();

	CalendarFlyout(DesktopScreen desktop) {
		this.desktop = desktop;
	}

	void opened() {
		this.month = YearMonth.now();
	}

	void draw() {
		LocalDate today = LocalDate.now();
		float x = Ui.width() - WIDTH - 12;
		float y = Ui.height() - DesktopScreen.TASKBAR - 12 - HEIGHT;
		this.desktop.panel(x, y, WIDTH, HEIGHT);
		Ui.text(Ui.Type.BODY, Component.literal(TODAY.format(today)), x + 18, y + 25, Ui.WHITE);
		Ui.line(x + 1, y + 48, WIDTH - 2, 0x20FFFFFF);
		Ui.text(Ui.Type.STRONG, Component.literal(MONTH.format(this.month)), x + 18, y + 72, Ui.WHITE);
		this.desktop.symbolButton("month.previous", BananaOs.text("calendar.previous"), "up", x + WIDTH - 88, y + 56, 34, 32, 14, () -> this.month = this.month.minusMonths(1));
		this.desktop.symbolButton("month.next", BananaOs.text("calendar.next"), "down", x + WIDTH - 50, y + 56, 34, 32, 14, () -> this.month = this.month.plusMonths(1));

		DayOfWeek first = WeekFields.of(Locale.getDefault()).getFirstDayOfWeek();
		float gridX = x + (WIDTH - 7 * CELL) / 2;
		for (int i = 0; i < 7; i++) {
			String name = first.plus(i).getDisplayName(TextStyle.SHORT, Locale.getDefault());
			Ui.centered(Ui.Type.CAPTION, Component.literal(name.substring(0, Math.min(2, name.length()))), gridX + i * CELL + CELL / 2, y + 108, Ui.WHITE);
		}
		LocalDate day = this.month.atDay(1);
		day = day.minusDays(Math.floorMod(day.getDayOfWeek().getValue() - first.getValue(), 7));
		for (int i = 0; i < 42; i++, day = day.plusDays(1)) {
			float centerX = gridX + i % 7 * CELL + CELL / 2;
			float centerY = y + 144 + i / 7 * CELL;
			boolean isToday = day.equals(today);
			if (isToday) {
				Ui.round(centerX - 17, centerY - 17, 34, 34, 17, Ui.ACCENT);
			}
			int color = isToday ? Ui.ON_ACCENT : YearMonth.from(day).equals(this.month) ? Ui.WHITE : 0xFF7E7E7E;
			Ui.centered(Ui.Type.CAPTION, Component.literal(Integer.toString(day.getDayOfMonth())), centerX, centerY, color);
		}
	}
}
