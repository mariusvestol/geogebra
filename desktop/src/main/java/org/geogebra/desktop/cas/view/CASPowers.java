package org.geogebra.desktop.cas.view;

import java.awt.event.KeyEvent;
import java.util.ArrayDeque;
import java.util.Deque;

import javax.swing.JTextField;

/**
 * Matched ^(...) groups in a single CAS row. All offsets refer to the
 * original document, including characters hidden by the math view.
 */
final class CASPowers {
	private final int[] levels;
	private final boolean[] hidden;

	private CASPowers(int length) {
		levels = new int[length + 1];
		hidden = new boolean[length];
	}

	/** @return null when the ordinary text view suffices. */
	static CASPowers parse(String text) {
		if (!text.contains("^(")) {
			return null;
		}
		CASPowers result = null;
		Deque<Integer> openings = new ArrayDeque<>();
		boolean quoted = false;
		for (int i = 0; i < text.length(); i++) {
			char ch = text.charAt(i);
			if (ch == '"') {
				quoted = !quoted;
			} else if (!quoted && ch == '(') {
				openings.push(i);
			} else if (!quoted && ch == ')' && !openings.isEmpty()) {
				int start = openings.pop();
				if (start > 0 && text.charAt(start - 1) == '^') {
					if (result == null) {
						result = new CASPowers(text.length());
					}
					result.hidden[start - 1] = true;
					result.hidden[start] = true;
					result.hidden[i] = true;
					result.levels[start + 1]++;
					result.levels[i + 1]--;
				}
			}
		}
		if (result != null) {
			for (int i = 1; i < result.levels.length; i++) {
				result.levels[i] += result.levels[i - 1];
			}
		}
		return result;
	}

	boolean hidden(int pos) {
		return pos >= 0 && pos < hidden.length && hidden[pos];
	}

	int level(int offset) {
		return levels[offset];
	}

	/**
	 * Keep groups balanced when a selection starts or ends inside a power.
	 * Complete powers inside the selection are removed along with their contents.
	 */
	String retainedDelimiters(int start, int end) {
		int common = level(start);
		for (int i = start + 1; i <= end && common > 0; i++) {
			common = Math.min(common, level(i));
		}
		StringBuilder retained = new StringBuilder();
		for (int i = common; i < level(start); i++) {
			retained.append(')');
		}
		for (int i = common; i < level(end); i++) {
			retained.append("^(");
		}
		return retained.toString();
	}

	static boolean handleKey(JTextField field, KeyEvent key, CASPowers powers) {
		boolean pressed = key.getID() == KeyEvent.KEY_PRESSED;
		boolean typed = key.getID() == KeyEvent.KEY_TYPED;
		if ((typed && key.getKeyChar() == '^')
				|| (pressed && key.getKeyCode() == KeyEvent.VK_DEAD_CIRCUMFLEX)) {
			int start = field.getSelectionStart();
			String before = field.getText().substring(0, start);
			if (before.chars().filter(c -> c == '"').count() % 2 == 1) {
				field.replaceSelection("^");
			} else {
				field.replaceSelection("^()");
				field.setCaretPosition(start + 2);
			}
			return true;
		}
		if (!pressed || powers == null || key.isControlDown() || key.isMetaDown()
				|| key.isAltDown()) {
			return false;
		}
		int code = key.getKeyCode();
		boolean erase = code == KeyEvent.VK_BACK_SPACE || code == KeyEvent.VK_DELETE;
		if (!erase && code != KeyEvent.VK_LEFT && code != KeyEvent.VK_RIGHT) {
			return false;
		}
		if (field.getSelectionStart() != field.getSelectionEnd()) {
			if (erase) {
				// Swing's default deletion bypasses replaceSelection().
				field.replaceSelection("");
				return true;
			}
			if (!key.isShiftDown()) {
				return false;
			}
		}

		int pos = field.getCaretPosition();
		boolean left = code == KeyEvent.VK_LEFT || code == KeyEvent.VK_BACK_SPACE;
		int adjacent = left ? pos - 1 : pos;
		if (!powers.hidden(adjacent)) {
			return false;
		}
		// Enter or leave the script in one step, skipping both '^' and '('.
		String text = field.getText();
		boolean closing = text.charAt(adjacent) == ')';
		int target = closing ? adjacent + (left ? 0 : 1)
				: text.lastIndexOf('^', adjacent) + (left ? 0 : 2);
		// Cancel an empty slot instead of leaving an invalid power behind.
		int opening = text.lastIndexOf("^()", adjacent);
		if (opening >= 0 && adjacent < opening + 3
				&& (erase || (!key.isShiftDown() && pos == opening + 2))) {
			field.select(opening, opening + 3);
			field.replaceSelection("");
			return true;
		}
		if (key.isShiftDown()) {
			field.moveCaretPosition(target);
		} else {
			field.setCaretPosition(target);
		}
		return true;
	}
}
