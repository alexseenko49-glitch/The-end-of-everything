package com.theendofeverything.client.screen;

import com.theendofeverything.TheEndOfEverything;
import com.theendofeverything.client.networking.ClientAnomalyState;
import com.theendofeverything.data.JournalEntry;
import com.theendofeverything.data.WorldPhase;
import com.theendofeverything.networking.WorldStatePayload;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * The Anomaly Journal: a two-page book. The first page shows the live world status (phase, stage,
 * HP, discoveries); then one entry per page in {@link JournalEntry} order. Undiscovered entries
 * show "???" until the server unlocks them.
 */
public class AnomalyJournalScreen extends Screen {
	private static final Identifier TEXTURE = TheEndOfEverything.id("textures/gui/journal.png");
	private static final int BOOK_W = 256;
	private static final int BOOK_H = 200;
	private static final int PAGE_W = 100;
	private static final int TEXT_COLOR = 0xFF2E1A3D;
	private static final int TITLE_COLOR = 0xFF5B1E8C;
	private int spread;
	private ButtonWidget prev;
	private ButtonWidget next;

	public AnomalyJournalScreen() {
		super(Text.translatable("screen.the_end_of_everything.journal"));
	}

	private int pageCount() {
		return JournalEntry.values().length + 1;
	}

	private int spreadCount() {
		return (pageCount() + 1) / 2;
	}

	@Override
	protected void init() {
		int left = (this.width - BOOK_W) / 2;
		int top = (this.height - BOOK_H) / 2;
		prev = this.addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> turn(-1)).dimensions(left + 14, top + BOOK_H - 4, 20, 20).build());
		next = this.addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> turn(1)).dimensions(left + BOOK_W - 34, top + BOOK_H - 4, 20, 20).build());
		this.addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), b -> this.close()).dimensions(this.width / 2 - 40, top + BOOK_H - 4, 80, 20).build());
		updateButtons();
	}

	private void turn(int dir) {
		spread = Math.max(0, Math.min(spreadCount() - 1, spread + dir));
		updateButtons();
	}

	private void updateButtons() {
		if (prev != null) {
			prev.active = spread > 0;
			next.active = spread < spreadCount() - 1;
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if (verticalAmount != 0) {
			turn(verticalAmount > 0 ? -1 : 1);
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
		super.render(context, mouseX, mouseY, deltaTicks);
		int left = (this.width - BOOK_W) / 2;
		int top = (this.height - BOOK_H) / 2;
		drawPage(context, spread * 2, left + 22, top + 16);
		drawPage(context, spread * 2 + 1, left + 134, top + 16);
		Text footer = Text.literal((spread + 1) + " / " + spreadCount());
		context.drawText(this.textRenderer, footer, left + BOOK_W / 2 - this.textRenderer.getWidth(footer) / 2, top + BOOK_H - 20, TEXT_COLOR, false);
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
		super.renderBackground(context, mouseX, mouseY, deltaTicks);
		int left = (this.width - BOOK_W) / 2;
		int top = (this.height - BOOK_H) / 2;
		context.drawTexture(RenderPipelines.GUI_TEXTURED, TEXTURE, left, top, 0, 0, BOOK_W, BOOK_H, 256, 256);
	}

	private void drawPage(DrawContext context, int page, int x, int y) {
		if (page >= pageCount()) {
			return;
		}
		if (page == 0) {
			drawStatus(context, x, y);
			return;
		}
		JournalEntry entry = JournalEntry.values()[page - 1];
		boolean unlocked = ClientAnomalyState.isUnlocked(entry);
		Text title = unlocked ? Text.translatable(entry.titleKey()) : Text.literal("???");
		int yy = drawWrapped(context, title, x, y, TITLE_COLOR, 3);
		yy += 4;
		Text body = unlocked ? Text.translatable(entry.textKey()) : Text.translatable("journal.the_end_of_everything.locked");
		drawWrapped(context, body, x, yy, TEXT_COLOR, 15);
	}

	private void drawStatus(DrawContext context, int x, int y) {
		int yy = drawWrapped(context, Text.translatable("journal.the_end_of_everything.status.title"), x, y, TITLE_COLOR, 2) + 4;
		WorldPhase phase = ClientAnomalyState.phase();
		List<Text> lines = new ArrayList<>();
		lines.add(Text.translatable("journal.the_end_of_everything.status.phase", Text.translatable(phase.translationKey())));
		WorldStatePayload s = ClientAnomalyState.state();
		if (phase == WorldPhase.COUNTDOWN) {
			lines.add(Text.translatable("journal.the_end_of_everything.status.countdown", ClientAnomalyState.countdownLeft() / 20));
		}
		if (s != null && phase.hasBlackHole()) {
			lines.add(Text.translatable("journal.the_end_of_everything.status.stage", roman(s.stage())));
			lines.add(Text.translatable("journal.the_end_of_everything.status.hp", s.hp(), s.maxHp()));
			lines.add(Text.translatable("journal.the_end_of_everything.status.radius", Math.round(s.radius())));
		}
		lines.add(Text.translatable("journal.the_end_of_everything.status.discoveries", ClientAnomalyState.unlockedCount(), JournalEntry.values().length));
		for (Text line : lines) {
			yy = drawWrapped(context, line, x, yy, TEXT_COLOR, 3) + 2;
		}
	}

	private int drawWrapped(DrawContext context, Text text, int x, int y, int color, int maxLines) {
		List<OrderedText> lines = this.textRenderer.wrapLines(text, PAGE_W);
		int count = 0;
		for (OrderedText line : lines) {
			if (count++ >= maxLines) {
				break;
			}
			context.drawText(this.textRenderer, line, x, y, color, false);
			y += 9;
		}
		return y;
	}

	private static String roman(int n) {
		return switch (n) {
			case 1 -> "I";
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			default -> "V";
		};
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
