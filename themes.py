"""Writes the BetterUi look as Gboard theme packages: one per side (light, dark) and kind (glass, solid).

glass: the keyboard areas are see-through, the module paints the rounded panel behind them.
solid: the areas carry the panel colour themselves, for when the module cannot paint.
The colours follow BetterUi Keyboard 1.4, written as signed ARGB.
"""
import json
import sys
import zipfile

ACTION, ACTION_PRESSED = -16087809, -16752448
SIDES = {
    "dark": dict(light=False, panel=-15329770, key=721420287, pressed=1509949439, popup=-11119018, text=-1,
                 text2=-1711276033, search=1728053247),
    "light": dict(light=True, panel=-1512978, key=-218103809, pressed=-4604473, popup=-1, text=-16053492,
                  text2=-2147483648, search=855638016),
}
CLEAR = "#00000000"


def css(argb):
    """Gboard's style sheets want the opacity last."""
    v = argb & 0xFFFFFFFF
    return "#%06X%02X" % (v & 0xFFFFFF, v >> 24)


def over(top, base):
    """The solid colour that a see-through one gives on the panel."""
    t, b = top & 0xFFFFFFFF, base & 0xFFFFFFFF
    a = (t >> 24) / 255
    mix = [round((t >> s & 255) * a + (b >> s & 255) * (1 - a)) for s in (16, 8, 0)]
    return -0x1000000 | mix[0] << 16 | mix[1] << 8 | mix[2]


def rule(selectors, **values):
    body = "".join(f" {k}: {v};" for k, v in values.items())
    return ", ".join(selectors) + " {" + body + " }\n"


def sheets(side, glass):
    c = SIDES[side]
    panel, text, text2 = css(c["panel"]), css(c["text"]), css(c["text2"])
    key, pressed, popup = css(c["key"]), css(c["pressed"]), css(c["popup"])
    action, action_pressed, white = css(ACTION), css(ACTION_PRESSED), "#FFFFFFFF"
    # Cards and chips can lie on top of keys, so they must hide what is below them.
    card, card_on = css(over(c["key"], c["panel"])), css(over(c["pressed"], c["panel"]))
    line = css((0x24 << 24) | (0 if c["light"] else 0xFFFFFF))
    defs = {
        "default_label_color": text, "default_label_color2": text, "default_label_color_variant": text2,
        "default_keyboard_background_primary_color": panel, "default_keyboard_background_primary_color2": panel,
        "default_keyboard_background_secondary_color": panel, "default_keyboard_background_secondary_color2": panel,
        "default_keyboard_background_header_color": panel,
        "navbar_background": CLEAR if glass else panel,
        "default_bordered_key_color": key, "default_bordered_key_color2": key,
        "default_bordered_key_color_hovered": key, "default_bordered_key_color_pressed": pressed,
        "default_bordered_key_dark_color": key, "default_bordered_key_dark_color_hovered": key,
        "default_bordered_key_dark_color_pressed": pressed,
        "default_bordered_key_dark_color_contrast": text, "default_bordered_key_dark_color_contrast2": text2,
        "default_borderless_key_dark_color_contrast": text,
        "default_borderless_space_bar_color": key, "default_borderless_space_bar_color_hovered": key,
        "default_borderless_space_bar_color_pressed": pressed,
        "default_transparent_key_color": CLEAR, "default_transparent_key_color_hovered": key,
        "default_transparent_key_color_pressed": pressed,
        "default_action_key_background_color": action, "default_action_key_background_color_hovered": action,
        "default_action_key_background_color_pressed": action_pressed,
        "default_action_key_background_color_contrast": white,
        "default_action_key_background_color_pressed_contrast": white,
        "default_generic_accent_color": action, "default_generic_accent_color2": action,
        "default_generic_accent_color_hovered": action, "default_generic_accent_color_pressed": action_pressed,
        "default_generic_accent_color_strong": action, "default_generic_accent_color_contrast": white,
        "default_generic_accent_color_contrast2": white, "default_generic_accent_color_pressed_contrast": white,
        "default_pill_shaped_key_color": key, "default_pill_shaped_key_color_hovered": key,
        "default_pill_shaped_key_color_pressed": pressed,
        "default_pill_shaped_key_label_color": text, "default_pill_shaped_key_label_color_pressed": text,
        "default_popup_background_color": popup, "default_popup_label_color": text,
        "default_popup_label_color_pressed": white, "default_popup_item_color_pressed": action,
        "default_chip_background_color": card, "default_chip_background_color2": card,
        "default_background_corner_radius": 8, "square_key_corner_radius": 8, "default_keytop_elevation": 0,
        "color_clipboard_item_background": card, "color_candidate_separator": line,
        "color_expression_category_inactive": text2, "color_expression_content_accented": action,
        "color_expression_footer_background": CLEAR if glass else panel,
    }
    # BetterUi shows a switched-on shift with the filled arrow only.
    for kind in ("bordered_function_key", "function_key"):
        defs |= {f"default_{kind}_color_active": key, f"default_{kind}_color_active_hovered": key,
                 f"default_{kind}_color_active_pressed": pressed, f"default_{kind}_color_active_contrast": text}
    defs["default_function_key_color_active_pressed_contrast"] = text

    areas = [".keyboard-background", ".keyboard-body-area", ".keyboard-base-area", ".keyboard-base-area.keyboard-outline",
             ".keyboard-header-area", ".keyboard-header-area.panel", ".keyboard-header-area.panel.v2",
             ".keyboard-header-area.for-expression-nav", ".keyboard-body-area.for-non-prime-body",
             ".bg.expression-keyboard-background", ".candidates-area", ".navbar",
             ".navbar.for-expression-footer"]
    rules = rule(areas, background_color=CLEAR if glass else panel)
    if glass:
        rules += rule([".divider.horizontal.top.for-keyboard-base-area"], color=CLEAR)
    rules += rule([".keytop", ".keytop.dark", ".keytop.for-action-key", ".keytop.for-space-bar",
                   ".keytop.for-capslock-key", ".keytop.for-modifier-key"], elevation=0, shadow_color=CLEAR)
    border = rules + rule([".keytop.for-action-key", ".keytop.for-space-bar", ".keytop.for-capslock-key",
                           ".keytop.for-modifier-key"], background_shape="rectangle", background_corner_radius=8)
    border += rule([".icon.for-action-key", ".icon.for-action-key:pressed", ".label.for-action-key"], color=white)
    return "".join(f"@def {k} {v};\n" for k, v in defs.items()), rules, border


def write(path, side, glass):
    variables, rules, border = sheets(side, glass)
    meta = {"format_version": 3, "id": path.rsplit("/", 1)[-1][:-4], "name": "GboardOrigin", "prefer_key_border": True,
            "lock_key_border": True, "is_light_theme": SIDES[side]["light"],
            "style_sheets": ["variables.css", "rules.css"],
            "flavors": [{"type": "BORDER", "style_sheets": ["variables.css", "border.css"]}]}
    with zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as z:
        for name, text in (("metadata.json", json.dumps(meta, indent=1)), ("variables.css", variables),
                           ("rules.css", rules), ("border.css", border)):
            z.writestr(zipfile.ZipInfo(name, (2008, 1, 1, 0, 0, 0)), text, zipfile.ZIP_DEFLATED)


for side in SIDES:
    for glass in (True, False):
        write(f"{sys.argv[1]}/gboardorigin_{side}_{'glass' if glass else 'solid'}.zip", side, glass)
