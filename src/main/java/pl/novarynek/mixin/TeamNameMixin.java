package pl.novarynek.mixin;

import net.minecraft.scoreboard.AbstractTeam;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.novarynek.SidebarPreview;

@Mixin(Team.class)
public abstract class TeamNameMixin {
    @Inject(method = "decorateName(Lnet/minecraft/scoreboard/AbstractTeam;Lnet/minecraft/text/Text;)Lnet/minecraft/text/MutableText;", at = @At("RETURN"), cancellable = true)
    private static void nova$renderName(AbstractTeam team, Text name, CallbackInfoReturnable<MutableText> cir) {
        MutableText original = cir.getReturnValue();
        MutableText preview = SidebarPreview.rewrite(original);
        if (preview != original) cir.setReturnValue(preview);
    }
}
