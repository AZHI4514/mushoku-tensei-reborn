package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.magic.core.SpellView;

/** Dev-only: lets the acceptance driver read the client's confirmed spell view. */
public final class DevView {
    private DevView() {}
    public static SpellView view() { return MagicUi.view; }
}
