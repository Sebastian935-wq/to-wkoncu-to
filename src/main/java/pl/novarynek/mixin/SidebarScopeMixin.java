package pl.novarynek.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.novarynek.SidebarPreview;

@Mixin(InGameHud.class)
public abstract class SidebarScopeMixin {
    @Inject(method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/scoreboard/ScoreboardObjective;)V", at = @At("HEAD"))
    private void nova$begin(DrawContext context, ScoreboardObjective objective, CallbackInfo ci) {
        SidebarPreview.begin(objective.getDisplayName());
    }
    @Inject(method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/scoreboard/ScoreboardObjective;)V", at = @At("RETURN"))
    private void nova$end(DrawContext context, ScoreboardObjective objective, CallbackInfo ci) {
        SidebarPreview.end();
    }
}
