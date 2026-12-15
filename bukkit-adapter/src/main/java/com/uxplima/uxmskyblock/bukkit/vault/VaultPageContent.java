package com.uxplima.uxmskyblock.bukkit.vault;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.inventory.ItemStack;

import com.uxplima.uxmlib.menu.providers.ContentClick;
import com.uxplima.uxmlib.menu.providers.ContentProvider;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.menu.spec.ContentRegionSpec;
import com.uxplima.uxmskyblock.bukkit.vault.IslandVaultWindow.VaultHolder;
import org.jspecify.annotations.Nullable;

final class VaultPageContent implements ContentProvider {

    private static final long ONE_GESTURE_NANOS = 250_000_000L;

    private final IslandVaultWindow window;
    private final Map<UUID, Long> refusedAt = new ConcurrentHashMap<>();

    VaultPageContent(IslandVaultWindow window) {
        this.window = Objects.requireNonNull(window, "window must not be null");
    }

    @Override
    public List<@Nullable ItemStack> render(MenuContext ctx, ContentRegionSpec region) {
        List<@Nullable ItemStack> page = new ArrayList<>();
        VaultHolder holder = live(ctx);
        if (holder == null) {
            return page;
        }
        for (ItemStack stack : holder.openedWith()) {
            page.add(stack.getType().isAir() ? null : stack.clone());
        }
        return page;
    }

    @Override
    public boolean repaintsOnRedraw() {
        return false;
    }

    @Override
    public boolean allows(MenuContext ctx, ContentRegionSpec region, ContentClick click) {
        VaultHolder holder = live(ctx);
        if (holder == null) {
            return false;
        }
        boolean takesOut = click.kind() != ContentClick.Kind.INSERT;
        boolean putsIn = click.kind() != ContentClick.Kind.TAKE;
        if (takesOut && !holder.mayWithdraw()) {
            refuse(ctx, true);
            return false;
        }
        if (putsIn && !holder.mayDeposit()) {
            refuse(ctx, false);
            return false;
        }
        return true;
    }

    @Override
    public void readBack(MenuContext ctx, ContentRegionSpec region, List<@Nullable ItemStack> contents) {
        refusedAt.remove(ctx.viewer().getUniqueId());
        VaultHolder holder = ctx.subjectRaw().orElse(null) instanceof VaultHolder page ? page : null;
        if (holder != null && holder.takeTheWrite()) {
            window.commit(ctx.viewer(), holder, contents.toArray(new ItemStack[0]));
        }
    }

    private void refuse(MenuContext ctx, boolean takingOut) {
        long now = System.nanoTime();
        Long last = refusedAt.put(ctx.viewer().getUniqueId(), now);
        if (last == null || now - last > ONE_GESTURE_NANOS) {
            window.sayTheRoleRefused(ctx.viewer(), takingOut);
        }
    }

    private static @Nullable VaultHolder live(MenuContext ctx) {
        return ctx.subjectRaw().orElse(null) instanceof VaultHolder holder
                        && !holder.written().get()
                ? holder
                : null;
    }
}
