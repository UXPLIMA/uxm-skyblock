package com.uxplima.uxmskyblock.bukkit.tradewinds;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.bukkit.inventory.ItemStack;

import com.uxplima.uxmlib.menu.providers.ContentClick;
import com.uxplima.uxmlib.menu.providers.ContentProvider;
import com.uxplima.uxmlib.menu.providers.OwnRowsClick;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.menu.spec.ContentRegionSpec;
import org.jspecify.annotations.Nullable;

final class HoldContent implements ContentProvider {

    private final CargoHolds holds;

    HoldContent(CargoHolds holds) {
        this.holds = Objects.requireNonNull(holds, "holds");
    }

    @Override
    public List<@Nullable ItemStack> render(MenuContext ctx, ContentRegionSpec region) {
        List<@Nullable ItemStack> painted = new ArrayList<>();
        CargoHolds.View view = viewOf(ctx);
        if (view == null) {
            return painted;
        }
        for (ItemStack stack : view.shown()) {
            painted.add(stack == null ? null : stack.clone());
        }
        return painted;
    }

    @Override
    public void clicked(MenuContext ctx, ContentRegionSpec region, ContentClick click) {
        CargoHolds.View view = viewOf(ctx);
        if (view == null || click.index() >= view.slots()) {
            return;
        }
        holds.request(ctx.viewer(), view, true, click.index(), view.shown()[click.index()]);
    }

    @Override
    public boolean ownRowsClicked(MenuContext ctx, ContentRegionSpec region, OwnRowsClick click) {
        CargoHolds.View view = viewOf(ctx);
        if (view == null) {
            return false;
        }
        holds.request(
                ctx.viewer(),
                view,
                false,
                click.inventorySlot(),
                ctx.viewer().getInventory().getItem(click.inventorySlot()));
        return true;
    }

    private static CargoHolds.@Nullable View viewOf(MenuContext ctx) {
        return ctx.subjectRaw().orElse(null) instanceof CargoHolds.View view ? view : null;
    }
}
