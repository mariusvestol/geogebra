package org.geogebra.desktop.cas.view;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;

import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.FieldView;
import javax.swing.text.Position;

/** Use the same raised glyph positions for painting, clicking and the Swing caret. */
final class CASPowerView extends FieldView {
	private final CASInputField field;
	private CASPowers layout;
	private Font base;
	private int[] x;
	private FontMetrics[] metrics;

	CASPowerView(Element element, CASInputField field) {
		super(element);
		this.field = field;
	}

	private boolean layoutPowers() {
		CASPowers powers = field.powers();
		if (powers == null) {
			return false;
		}
		if (powers == layout && field.getFont().equals(base)) {
			return true;
		}
		layout = powers;
		base = field.getFont();
		metrics = new FontMetrics[] {field.getFontMetrics(base),
				field.getFontMetrics(base.deriveFont(base.getSize2D() * .75f)),
				field.getFontMetrics(base.deriveFont(base.getSize2D() * .60f))};
		String text = field.getText();
		x = new int[text.length() + 1];
		for (int i = 0; i < text.length(); i++) {
			char ch = text.charAt(i);
			int width = fontAt(i).charWidth(ch);
			if (layout.hidden(i)) {
				// Keep a small target for the caret in an empty exponent.
				width = ch == ')' && text.charAt(i - 1) == '('
						? fontAt(i).charWidth('0') : ch == '^' ? 0 : 1;
			}
			x[i + 1] = x[i] + width;
		}
		return true;
	}

	private FontMetrics fontAt(int offset) {
		return metrics[Math.min(layout.level(offset), metrics.length - 1)];
	}

	private int baseline(int offset, Rectangle area) {
		int level = Math.min(layout.level(offset), 2);
		int y = area.y + area.height - metrics[0].getDescent();
		return y - Math.round(base.getSize2D() * (level == 0 ? 0 : level == 1 ? .40f : .64f));
	}

	@Override
	public float getPreferredSpan(int axis) {
		if (axis == X_AXIS && layoutPowers()) {
			return x[x.length - 1];
		}
		return super.getPreferredSpan(axis);
	}

	@Override
	public Shape modelToView(int pos, Shape allocation, Position.Bias bias)
			throws BadLocationException {
		if (!layoutPowers() || pos < 0 || pos >= x.length) {
			return super.modelToView(pos, allocation, bias);
		}
		Rectangle area = adjustAllocation(allocation).getBounds();
		FontMetrics fm = fontAt(pos);
		return new Rectangle(area.x + x[pos], baseline(pos, area) - fm.getAscent(),
				1, fm.getHeight());
	}

	@Override
	public int viewToModel(float px, float py, Shape allocation, Position.Bias[] bias) {
		if (!layoutPowers()) {
			return super.viewToModel(px, py, allocation, bias);
		}
		bias[0] = Position.Bias.Forward;
		float dx = px - adjustAllocation(allocation).getBounds().x;
		for (int i = 0; i < x.length - 1; i++) {
			// The middle of the invisible "^(" prefix is not a caret stop.
			if (i > 0 && x[i] == x[i - 1]) {
				continue;
			}
			if (dx <= (x[i] + x[i + 1]) / 2f) {
				return i;
			}
		}
		return x.length - 1;
	}

	@Override
	public void paint(Graphics g, Shape allocation) {
		if (!layoutPowers()) {
			super.paint(g, allocation);
			return;
		}
		Rectangle area = adjustAllocation(allocation).getBounds();
		String text = field.getText();
		Color[] colors = field.syntaxColors(text);
		Graphics2D copy = (Graphics2D) g.create();
		try {
			copy.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
					RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			int start = field.getSelectionStart();
			int end = field.getSelectionEnd();
			for (int i = 0; i < text.length(); i++) {
				int left = area.x + x[i];
				int y = baseline(i, area);
				FontMetrics fm = fontAt(i);
				boolean selected = field.hasFocus() && i >= start && i < end;
				if (selected) {
					copy.setColor(field.getSelectionColor());
					copy.fillRect(left, y - fm.getAscent(), x[i + 1] - x[i], fm.getHeight());
				}
				if (layout.hidden(i)) {
					if (text.charAt(i) == ')' && text.charAt(i - 1) == '(') {
						copy.setColor(Color.LIGHT_GRAY);
						copy.drawRect(left, y - fm.getAscent() + 2,
								x[i + 1] - x[i] - 1, fm.getAscent() - 1);
					}
					continue;
				}
				copy.setFont(fm.getFont());
				Color normal = colors == null ? field.getForeground() : colors[i];
				copy.setColor(selected ? field.getSelectedTextColor() : normal);
				copy.drawString(text.substring(i, i + 1), left, y);
			}
		} finally {
			copy.dispose();
		}
	}
}
