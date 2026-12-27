package org.geogebra.desktop.cas.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.event.KeyEvent;

import javax.swing.JTextField;
import javax.swing.text.DefaultCaret;

import org.junit.Before;
import org.junit.Test;

public class CASPowersTest {
	private final JTextField input = new JTextField();

	@Before
	public void trackEditsOnTestThread() {
		// No window or Swing event loop is needed for these document tests.
		((DefaultCaret) input.getCaret()).setUpdatePolicy(DefaultCaret.ALWAYS_UPDATE);
	}

	private void type(String text) {
		for (char c : text.toCharArray()) {
			KeyEvent event = new KeyEvent(input, KeyEvent.KEY_TYPED, 0, 0,
					KeyEvent.VK_UNDEFINED, c);
			if (!CASPowers.handleKey(input, event, CASPowers.parse(input.getText()))) {
				input.replaceSelection(String.valueOf(c));
			}
		}
	}

	private boolean press(int code) {
		KeyEvent event = new KeyEvent(input, KeyEvent.KEY_PRESSED, 0, 0,
				code, KeyEvent.CHAR_UNDEFINED);
		return CASPowers.handleKey(input, event, CASPowers.parse(input.getText()));
	}

	@Test
	public void raisesWholeExpressionUntilRightArrow() {
		type("2^x+3");
		CASPowers power = CASPowers.parse(input.getText());
		assertEquals("2^(x+3)", input.getText());
		assertTrue(power.hidden(1));
		assertTrue(power.hidden(2));
		assertTrue(power.hidden(6));
		for (int i = 3; i <= 6; i++) {
			assertEquals(1, power.level(i));
		}
		assertTrue(press(KeyEvent.VK_RIGHT));
		assertEquals(0, power.level(input.getCaretPosition()));
		type("+5");
		assertEquals("2^(x+3)+5", input.getText());
		assertFalse(press(KeyEvent.VK_RIGHT));
	}

	@Test
	public void norwegianDeadKeyStartsAnEmptyRaisedSlotImmediately() {
		type("16");
		assertTrue(press(KeyEvent.VK_DEAD_CIRCUMFLEX));
		assertEquals("16^()", input.getText());
		assertEquals(1, CASPowers.parse(input.getText()).level(input.getCaretPosition()));
		type("-1/2");
		assertTrue(press(KeyEvent.VK_RIGHT));
		type("+3");
		assertEquals("16^(-1/2)+3", input.getText());
	}

	@Test
	public void nestedExpressionsExitOneLevelAtATime() {
		type("2^3^2");
		assertEquals(2, CASPowers.parse(input.getText()).level(input.getCaretPosition()));
		assertTrue(press(KeyEvent.VK_RIGHT));
		type("+1");
		assertTrue(press(KeyEvent.VK_RIGHT));
		type("+5");
		assertEquals("2^(3^(2)+1)+5", input.getText());
	}

	@Test
	public void arrowBackIntoPowerAllowsEditingExistingInput() {
		type("x^(a+b)/2");
		assertTrue(press(KeyEvent.VK_RIGHT));
		assertTrue(press(KeyEvent.VK_LEFT));
		type("-1");
		assertEquals("x^((a+b)/2-1)", input.getText());
		input.setCaretPosition(1);
		assertTrue(press(KeyEvent.VK_RIGHT));
		assertEquals(3, input.getCaretPosition());
		assertTrue(press(KeyEvent.VK_LEFT));
		assertEquals(1, input.getCaretPosition());
	}

	@Test
	public void emptyPowersCancelCleanly() {
		type("x^");
		assertTrue(press(KeyEvent.VK_BACK_SPACE));
		assertEquals("x", input.getText());
		type("^");
		assertTrue(press(KeyEvent.VK_RIGHT));
		assertEquals("x", input.getText());
	}

	@Test
	public void ordinaryTextAndIncompleteInputRemainLiteral() {
		assertNull(CASPowers.parse("a+b"));
		assertNull(CASPowers.parse("x^(a"));
		type("\"a^(b)\"");
		assertEquals("\"a^(b)\"", input.getText());
		assertNull(CASPowers.parse(input.getText()));
		assertFalse(press(KeyEvent.VK_RIGHT));
	}

	@Test
	public void partialSelectionPreservesOnlyUnpairedDelimiters() {
		CASPowers power = CASPowers.parse("2^(3)+4^(5)");
		assertEquals(")", power.retainedDelimiters(3, 6));
		assertEquals("^(", power.retainedDelimiters(5, 9));
		assertEquals(")^(", power.retainedDelimiters(3, 10));
		assertEquals("", power.retainedDelimiters(0, 11));
	}
}
