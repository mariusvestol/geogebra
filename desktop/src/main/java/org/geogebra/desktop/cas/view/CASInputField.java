package org.geogebra.desktop.cas.view;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.event.KeyEvent;

import javax.swing.plaf.basic.BasicTextFieldUI;
import javax.swing.text.Element;
import javax.swing.text.View;

import org.geogebra.desktop.gui.inputfield.AutoCompleteTextFieldD;
import org.geogebra.desktop.gui.inputfield.KeyNavigation;
import org.geogebra.desktop.main.AppD;

/** The CAS still receives ordinary GeoGebra input, including the exponent grouping. */
final class CASInputField extends AutoCompleteTextFieldD {
	private static final long serialVersionUID = 1L;
	private boolean mathMode;
	private String lastText;
	private CASPowers powers;

	CASInputField(AppD app) {
		super(1, app, KeyNavigation.IGNORE, true);
		setCASInput(true);
		setMathMode(true);
	}

	@Override
	public void updateUI() {
		setUI(new BasicTextFieldUI() {
			@Override
			public View create(Element element) {
				return new CASPowerView(element, CASInputField.this);
			}
		});
	}

	void setMathMode(boolean enabled) {
		if (mathMode != enabled) {
			mathMode = enabled;
			// Linux XIM otherwise composes dead circumflex + e into ê before
			// Swing receives either key. Respect other configured input methods.
			if (AppD.LINUX && "".equals(System.getenv("XMODIFIERS"))) {
				enableInputMethods(!enabled);
			}
		}
	}

	CASPowers powers() {
		if (!mathMode) {
			return null;
		}
		String text = getText();
		if (!text.equals(lastText)) {
			lastText = text;
			powers = CASPowers.parse(text);
		}
		return powers;
	}

	Color[] syntaxColors(String text) {
		return hasFocus() && enableColoring() ? getInputColors(text) : null;
	}

	@Override
	public void paintComponent(Graphics g) {
		if (powers() == null) {
			super.paintComponent(g);
		} else {
			// MyTextFieldD's fixed-baseline overlay would paint the raw syntax.
			getUI().update(g, this);
		}
	}

	@Override
	public void replaceSelection(String replacement) {
		int start = getSelectionStart();
		int end = getSelectionEnd();
		if (start != end && powers() != null) {
			String retained = powers.retainedDelimiters(start, end);
			if (!retained.isEmpty()) {
				String inserted = replacement == null ? "" : replacement;
				super.replaceSelection(inserted + retained);
				setCaretPosition(start + inserted.length());
				return;
			}
		}
		super.replaceSelection(replacement);
	}

	@Override
	public void processKeyEvent(KeyEvent event) {
		if (mathMode && isEditable() && !event.isConsumed()
				&& CASPowers.handleKey(this, event, powers())) {
			event.consume();
			return;
		}
		super.processKeyEvent(event);
	}
}
