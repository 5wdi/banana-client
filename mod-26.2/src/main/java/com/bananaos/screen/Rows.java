package com.bananaos.screen;

import com.bananaos.Ui;
import com.bananaos.client.Module;
import com.bananaos.client.Option;
import com.bananaos.client.Toasts;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

/** Things to set below each other, for a page that scrolls. */
final class Rows {
	private static final float PAD = 14;
	private static final float SPACE = 8;

	private interface Row {
		float height(float w);

		void draw(float x, float y, float w, float appeared, BananaClientScreen.Colors c, long now);
	}

	private final BananaClientScreen screen;
	private final List<Row> rows = new ArrayList<>();

	Rows(BananaClientScreen screen) {
		this.screen = screen;
	}

	/** A title over the next ones. */
	Rows heading(String symbol, String title) {
		Component text = Component.literal(title);
		this.rows.add(new Row() {
			@Override
			public float height(float w) {
				return 30;
			}

			@Override
			public void draw(float x, float y, float w, float appeared, BananaClientScreen.Colors c, long now) {
				Ui.symbol(symbol, x + 4, y + 10, 16, c.accent());
				Ui.text(Ui.Type.STRONG, text, x + 28, y + 18, c.text());
			}
		});
		return this;
	}

	/** A small text, broken into lines. */
	Rows note(String text) {
		this.rows.add(new Row() {
			private List<Component> lines = List.of();
			private float linesFor;

			@Override
			public float height(float w) {
				if (this.linesFor != w) {
					this.linesFor = w;
					this.lines = Toasts.wrap(Ui.Type.CAPTION, text, w - 12, 6);
				}
				return this.lines.size() * 16 + 4;
			}

			@Override
			public void draw(float x, float y, float w, float appeared, BananaClientScreen.Colors c, long now) {
				for (int i = 0; i < this.lines.size(); i++) {
					Ui.text(Ui.Type.CAPTION, this.lines.get(i), x + 6, y + 9 + i * 16, c.muted());
				}
			}
		});
		return this;
	}

	/** Something that can be turned on and off, as on every other page. */
	Rows module(Module module) {
		this.rows.add(new Row() {
			@Override
			public float height(float w) {
				return BananaClientScreen.CARD;
			}

			@Override
			public void draw(float x, float y, float w, float appeared, BananaClientScreen.Colors c, long now) {
				Rows.this.screen.drawCard(module, x, y, w, BananaClientScreen.CARD, appeared, c, now);
			}
		});
		return this;
	}

	Rows options(Option... options) {
		for (Option option : options) {
			this.rows.add(new Row() {
				@Override
				public float height(float w) {
					return BananaClientScreen.optionHeight(option, w - 2 * PAD) + 12;
				}

				@Override
				public void draw(float x, float y, float w, float appeared, BananaClientScreen.Colors c, long now) {
					Ui.card(x, y, w, this.height(w), 12, c.card(), c.line());
					if (option.choices.length == 0) {
						Rows.this.screen.drawNumber(option, x + PAD, y + 8, w - 2 * PAD, c);
					} else {
						Rows.this.screen.drawChoices(option, x + PAD, y + 6, w - 2 * PAD, c);
					}
				}
			});
		}
		return this;
	}

	/** A line of text with a button at its end. */
	Rows button(String id, java.util.function.Supplier<String> title, java.util.function.Supplier<String> text, String button, Runnable click) {
		Component name = Component.literal(button);
		this.rows.add(new Row() {
			@Override
			public float height(float w) {
				return 60;
			}

			@Override
			public void draw(float x, float y, float w, float appeared, BananaClientScreen.Colors c, long now) {
				Ui.card(x, y, w, 60, 12, c.card(), c.line());
				float left = Rows.this.screen.pill(id, name, x + w - 12, y + 12, true, c, click);
				Ui.text(Ui.Type.STRONG, Ui.fit(Ui.Type.STRONG, Component.literal(title.get()), left - x - PAD - 12), x + PAD, y + 21, c.text());
				Ui.text(Ui.Type.CAPTION, Ui.fit(Ui.Type.CAPTION, Component.literal(text.get()), left - x - PAD - 12), x + PAD, y + 40, c.muted());
			}
		});
		return this;
	}

	void draw(float x, float y, float w, float h, BananaClientScreen.Colors c, long now) {
		float inner = w - 24;
		float all = 24 - SPACE;
		for (Row row : this.rows) {
			all += row.height(inner) + SPACE;
		}
		this.screen.startScroll(x, y, w, h, all);
		float rowY = y + 12 - this.screen.scroll;
		int order = 1;
		for (Row row : this.rows) {
			float high = row.height(inner);
			if (rowY + high > y - 20 && rowY < y + h + 20) {
				float appeared = this.screen.appeared(now, Math.min(order, 12));
				Ui.opacity(this.screen.opacity * appeared);
				row.draw(x + 12, appeared < 1F && high != BananaClientScreen.CARD ? rowY + (1F - appeared) * 22 : rowY, inner, appeared, c, now);
			}
			rowY += high + SPACE;
			order++;
		}
		this.screen.endScroll(x, y, w, h, c);
	}
}
