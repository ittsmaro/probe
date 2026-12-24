package maro.probe.view;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import maro.probe.design.Tokens;
import maro.probe.design.Typefaces;
import maro.probe.design.Units;

/** The link card: one label, one field and the two actions, built in code. */
public final class InputCardView extends LinearLayout {

    private final TextView label;
    private final EditText field;
    private final ProbeButton inspect;
    private final ProbeButton paste;
    private final LinearLayout actions;

    private Tokens tokens;
    private boolean rtl;

    public InputCardView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        float pad = Units.dp(context, Tokens.GRID_DP * 2f);
        setPadding((int) pad, (int) pad, (int) pad, (int) pad);

        label = new TextView(context);
        label.setTextSize(Tokens.TYPE_SECONDARY);
        label.setTypeface(Typefaces.medium(context));
        addView(label, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        field = new EditText(context);
        field.setTextSize(Tokens.TYPE_BODY);
        field.setTypeface(Typefaces.regular(context));
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        field.setSingleLine(true);
        field.setBackground(null);
        float fieldPad = Units.dp(context, Tokens.GRID_DP * 1.75f);
        field.setPadding((int) fieldPad, (int) fieldPad, (int) fieldPad, (int) fieldPad);
        LayoutParams fieldParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        fieldParams.topMargin = Units.dpi(context, Tokens.GRID_DP);
        addView(field, fieldParams);

        actions = new LinearLayout(context);
        actions.setOrientation(HORIZONTAL);
        LayoutParams actionsParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        actionsParams.topMargin = Units.dpi(context, Tokens.GRID_DP * 1.5f);
        addView(actions, actionsParams);

        inspect = new ProbeButton(context);
        inspect.setStyle(ProbeButton.PRIMARY);
        paste = new ProbeButton(context);
        paste.setStyle(ProbeButton.GHOST);
        LayoutParams first = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        LayoutParams second = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        second.setMarginStart(Units.dpi(context, Tokens.GRID_DP));
        actions.addView(inspect, first);
        actions.addView(paste, second);
    }

    public void setTokens(Tokens tokens) {
        this.tokens = tokens;
        label.setTextColor(tokens.textSecondary);
        field.setTextColor(tokens.text);
        field.setHintTextColor(tokens.textMuted);
        GradientDrawable box = new GradientDrawable();
        box.setColor(tokens.surface);
        box.setCornerRadius(Units.dp(getContext(), Tokens.RADIUS_DP));
        box.setStroke(Units.dpi(getContext(), 1), tokens.divider);
        field.setBackground(box);
        GradientDrawable card = new GradientDrawable();
        card.setColor(tokens.surfaceSunken);
        card.setCornerRadius(Units.dp(getContext(), Tokens.RADIUS_DP * 1.25f));
        setBackground(card);
        inspect.setTokens(tokens);
        paste.setTokens(tokens);
    }

    public void setRtl(boolean rtl) {
        this.rtl = rtl;
        setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        label.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
        field.setGravity(rtl ? Gravity.RIGHT | Gravity.CENTER_VERTICAL : Gravity.LEFT | Gravity.CENTER_VERTICAL);
        // The row is laid out left to right and ordered by hand: the primary action sits at the
        // start edge of the reading direction, the secondary one at the end, in both languages.
        actions.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        actions.removeAllViews();
        View start = rtl ? paste : inspect;
        View end = rtl ? inspect : paste;
        LayoutParams startParams = new LayoutParams(
                rtl ? LayoutParams.WRAP_CONTENT : 0, LayoutParams.WRAP_CONTENT, rtl ? 0f : 1f);
        LayoutParams endParams = new LayoutParams(
                rtl ? 0 : LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, rtl ? 1f : 0f);
        endParams.leftMargin = Units.dpi(getContext(), Tokens.GRID_DP);
        actions.addView(start, startParams);
        actions.addView(end, endParams);
        inspect.setRtl(rtl);
        paste.setRtl(rtl);
    }

    public void setStrings(String labelText, String hint, String inspectText, String pasteText) {
        label.setText(labelText);
        field.setContentDescription(labelText);
        field.setHint(hint);
        inspect.setLabel(inspectText);
        paste.setLabel(pasteText);
    }

    public EditText field() {
        return field;
    }

    public ProbeButton inspectButton() {
        return inspect;
    }

    public ProbeButton pasteButton() {
        return paste;
    }
}
