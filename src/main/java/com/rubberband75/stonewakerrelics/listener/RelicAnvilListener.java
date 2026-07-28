package com.rubberband75.stonewakerrelics.listener;

import com.rubberband75.stonewakerrelics.config.PatternShape;
import com.rubberband75.stonewakerrelics.config.PluginSettings;
import com.rubberband75.stonewakerrelics.item.EnchantedBlockFactory;
import com.rubberband75.stonewakerrelics.item.EnchantmentPattern;
import com.rubberband75.stonewakerrelics.item.RelicDefinition;
import com.rubberband75.stonewakerrelics.item.RelicFactory;
import com.rubberband75.stonewakerrelics.reaction.BlockEligibilityService;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.view.AnvilView;

/**
 * The anvil recipe that replaces bridging's old offhand-relic gesture:
 * combine a relic (slot one) with a stack of a whitelisted block (slot two)
 * to spend exactly one relic and enchant a batch of blocks from slot two with
 * that relic's own {@link com.rubberband75.stonewakerrelics.item.RelicPattern#enchantment()}
 * — see {@link EnchantedBlockFactory} and {@link #enchantAmount}. Placing one
 * of the resulting Fill-enchanted blocks is what {@code BuildPlacementListener}
 * watches for.
 *
 * <p>This result is entirely custom, not vanilla repair/combine math, so it
 * fully intercepts the result slot rather than trusting vanilla's own
 * consumption logic — which has no notion of what a "relic" or a
 * "Fill-enchanted block" is and would apply the wrong item-count/XP rules to
 * them. {@link #onPrepareAnvil} only ever overrides the previewed result when
 * slot one/two form a valid relic+material pair; every other anvil use
 * (renaming, repairing, enchanted-book merging) is left entirely alone. For
 * the same reason, {@link #onClick} only intercepts clicks on the result slot
 * when the previewed result is one of ours (checked via
 * {@link EnchantedBlockFactory#parse}) — vanilla handles every other anvil
 * result exactly as it always has.
 */
public final class RelicAnvilListener implements Listener {

    private final Supplier<PluginSettings> settings;
    private final RelicFactory relicFactory;
    private final EnchantedBlockFactory enchantedBlockFactory;
    private final BlockEligibilityService eligibility;

    public RelicAnvilListener(Supplier<PluginSettings> settings, RelicFactory relicFactory,
            EnchantedBlockFactory enchantedBlockFactory, BlockEligibilityService eligibility) {
        this.settings = settings;
        this.relicFactory = relicFactory;
        this.enchantedBlockFactory = enchantedBlockFactory;
        this.eligibility = eligibility;
    }

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        if (!(event.getView().getPlayer() instanceof Player player) || !canUse(player)) {
            return;
        }
        Batch batch = computeBatch(event.getInventory());
        if (batch != null) {
            // Free: this recipe has its own cost (one relic + a batch of
            // material), not a vanilla XP-level cost, so the anvil shouldn't
            // show or charge one on top of that.
            event.getView().setRepairCost(0);
            event.setResult(batch.result);
        }
    }

    /**
     * Every click type on the result slot is treated the same — take one
     * batch — rather than distinguishing shift-click/hotbar-swap/double-click
     * the way vanilla taking does; simpler, and predictable regardless of how
     * the player takes it. The result always goes straight to the player's
     * inventory (overflow drops at their feet, same as {@code /stonewaker
     * give}) rather than onto the cursor, sidestepping vanilla's cursor-merge
     * rules entirely.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (event.getSlotType() != InventoryType.SlotType.RESULT
                || !(event.getClickedInventory() instanceof AnvilInventory anvil)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player) || !canUse(player)) {
            return;
        }
        if (enchantedBlockFactory.parse(anvil.getResult()).isEmpty()) {
            return;
        }
        event.setCancelled(true);
        Batch batch = computeBatch(anvil);
        if (batch == null) {
            anvil.setResult(null);
            return;
        }
        anvil.setFirstItem(batch.remainingRelics);
        anvil.setSecondItem(batch.remainingMaterial);
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(batch.result);
        for (ItemStack rest : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), rest);
        }
        if (event.getView() instanceof AnvilView anvilView) {
            anvilView.setRepairCost(0);
        }
        anvil.setResult(computeBatch(anvil) instanceof Batch next ? next.result : null);
    }

    private boolean canUse(Player player) {
        PluginSettings s = settings.get();
        return s.buildEnabled
                && s.isGameModeEnabled(player.getGameMode())
                && s.isWorldEnabled(player.getWorld().getName())
                && player.hasPermission("stonewaker.use");
    }

    /** One click's worth of consumption/production, or {@code null} if slot one/two don't form a valid recipe right now. */
    private Batch computeBatch(AnvilInventory anvil) {
        Optional<RelicDefinition> relic = relicFactory.parse(anvil.getFirstItem());
        ItemStack material = anvil.getSecondItem();
        if (relic.isEmpty() || material == null || material.getType().isAir()) {
            return null;
        }
        if (!eligibility.isFillMaterialAllowed(material) || !enchantedBlockFactory.isPlainItem(material)) {
            return null;
        }
        EnchantmentPattern enchantment = relic.get().pattern().enchantment();
        int amount = Math.min(enchantAmount(enchantment), material.getAmount());
        if (amount <= 0) {
            return null;
        }
        ItemStack remainingRelics = decremented(anvil.getFirstItem(), 1);
        ItemStack remainingMaterial = decremented(material, amount);
        ItemStack result = enchantedBlockFactory.createEnchantedBlock(material.getType(), enchantment, amount);
        return new Batch(remainingRelics, remainingMaterial, result);
    }

    /**
     * How many blocks one relic enchants: twice {@code enchantment}'s own
     * width times its "step axis" — {@code length} for the columns-built
     * enchantments (Bridging, Filling, Descending), {@code height} for the
     * one rows-built enchantment (Ascending), since that's the axis whose
     * count actually varies with how many steps the shape has (the other
     * axis is a fixed per-step cross-section, not a step count). E.g. the
     * shipped Excavate/Filling default (3 wide, 3 long) enchants 3x3x2 = 18
     * blocks per relic; the shipped Ascend/Ascending default (1 wide, 4 high)
     * enchants 1x4x2 = 8.
     */
    private int enchantAmount(EnchantmentPattern enchantment) {
        PatternShape shape = settings.get().enchantmentShapeFor(enchantment);
        int stepAxis = enchantment == EnchantmentPattern.ASCENDING ? shape.height() : shape.length();
        return shape.width() * stepAxis * 2;
    }

    /** {@code null} once {@code stack} would be fully spent — clearing the slot rather than leaving a zero-count stack behind. */
    private static ItemStack decremented(ItemStack stack, int by) {
        if (stack.getAmount() <= by) {
            return null;
        }
        ItemStack copy = stack.clone();
        copy.setAmount(copy.getAmount() - by);
        return copy;
    }

    private record Batch(ItemStack remainingRelics, ItemStack remainingMaterial, ItemStack result) {
    }
}
