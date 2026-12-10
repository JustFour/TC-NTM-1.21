package traincraft.client.jei;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;

import traincraft.Traincraft;
import traincraft.client.ClientRecipes;
import traincraft.production.MachineKind;
import traincraft.production.MachineRecipe;
import traincraft.production.ProductionRegistry;

@JeiPlugin
public final class TraincraftJeiPlugin implements IModPlugin {

    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(Traincraft.MODID, "jei");
    private static final List<MachineKind> KINDS = List.of(MachineKind.WORKBENCH, MachineKind.ASSEMBLY);

    private final Set<ResourceLocation> registered = new HashSet<>();
    private List<MachineCategory> categories = List.of();
    private IJeiRuntime runtime;

    public TraincraftJeiPlugin() {
        ClientRecipes.listen(this::addReceivedRecipes);
    }

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        categories = KINDS.stream().map(kind -> new MachineCategory(kind, registration.getJeiHelpers().getGuiHelper())).toList();
        registration.addRecipeCategories(categories.toArray(MachineCategory[]::new));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registered.clear();
        for (MachineCategory category : categories) {
            List<RecipeHolder<MachineRecipe>> recipes = ClientRecipes.machine(category.kind);
            recipes.forEach(holder -> registered.add(holder.id()));
            registration.addRecipes(category.getRecipeType(), recipes);
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (MachineCategory category : categories) {
            if (category.kind == MachineKind.ASSEMBLY) {
                registration.addRecipeCatalysts(category.getRecipeType(), ProductionRegistry.item(MachineKind.ASSEMBLY_I.id),
                        ProductionRegistry.item(MachineKind.ASSEMBLY_II.id), ProductionRegistry.item(MachineKind.ASSEMBLY.id));
            } else {
                registration.addRecipeCatalysts(category.getRecipeType(), ProductionRegistry.item(category.kind.id));
            }
        }
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
        // Retired Traincraft items stay registered for old worlds but are no longer part of the game, and so does
        // every vehicle whose model is not remade yet.
        List<net.minecraft.world.item.ItemStack> retired = net.minecraft.core.registries.BuiltInRegistries.ITEM.stream()
                .filter(item -> traincraft.ntm.LegacyItems.hidden(item) || !traincraft.vehicle.item.PlayableStock.playable(item))
                .map(net.minecraft.world.item.ItemStack::new).toList();
        if (!retired.isEmpty()) jeiRuntime.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.constants.VanillaTypes.ITEM_STACK, retired);
        addReceivedRecipes();
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
        registered.clear();
    }

    private void addReceivedRecipes() {
        if (runtime == null) return;
        for (MachineCategory category : categories) {
            List<RecipeHolder<MachineRecipe>> recipes = ClientRecipes.machine(category.kind).stream()
                    .filter(holder -> registered.add(holder.id())).toList();
            if (!recipes.isEmpty()) runtime.getRecipeManager().addRecipes(category.getRecipeType(), recipes);
        }
    }
}
