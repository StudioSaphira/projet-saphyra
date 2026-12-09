package net.saphyra.fabric.core.api.registry.mixin;

import net.fabricmc.fabric.impl.creativetab.FabricCreativeModeTabImpl;
import net.fabricmc.fabric.mixin.creativetab.CreativeModeTabAccessor;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.saphyra.fabric.core.api.registry.FabricTabPosition;
import net.saphyra.fabric.core.api.registry.FabricTabSettings;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Comparator;
import java.util.List;

/** Applies shared creative-tab behavior for every mod using Saphyra. */
@Mixin(CreativeModeTabs.class)
public abstract class CreativeTabOrderMixin {

    @Inject(method = "tryRebuildTabContents", at = @At("RETURN"))
    private static void saphyra$orderTabs(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) return;
        // Fabric 0.116.x has already paginated alphabetically. Reuse only our slots,
        // including page boundaries, leaving vanilla and other mods' positions intact.
        List<CreativeModeTab> tabs =
                FabricTabSettings.orderedTabs().stream()
                        .filter(CreativeModeTab::shouldDisplay)
                        .toList();
        List<FabricTabPosition> positions =
                tabs.stream()
                        .map(
                                tab ->
                                        new FabricTabPosition(
                                                ((FabricCreativeModeTabImpl) tab).fabric_getPage(),
                                                tab.row(),
                                                tab.column()))
                        .sorted(
                                Comparator.comparingInt(FabricTabPosition::page)
                                        .thenComparing(FabricTabPosition::row)
                                        .thenComparingInt(FabricTabPosition::column))
                        .toList();
        for (int i = 0; i < tabs.size(); i++) {
            CreativeModeTab tab = tabs.get(i);
            FabricTabPosition position = positions.get(i);
            ((FabricCreativeModeTabImpl) tab).fabric_setPage(position.page());
            ((CreativeModeTabAccessor) tab).setRow(position.row());
            ((CreativeModeTabAccessor) tab).setColumn(position.column());
        }
    }
}
