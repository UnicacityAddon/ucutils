package de.rettichlp.ucutils.common.services;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import static de.rettichlp.ucutils.UCUtils.LOGGER;
import static de.rettichlp.ucutils.UCUtils.messageService;
import static de.rettichlp.ucutils.UCUtils.player;
import static de.rettichlp.ucutils.UCUtils.storage;
import static de.rettichlp.ucutils.UCUtils.utilService;
import static java.lang.System.currentTimeMillis;
import static java.util.Comparator.comparingDouble;
import static java.util.Optional.empty;
import static java.util.Optional.ofNullable;
import static net.minecraft.core.BlockPos.ZERO;
import static net.minecraft.core.Direction.DOWN;
import static net.minecraft.core.component.DataComponents.CUSTOM_DATA;
import static net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA;
import static net.minecraft.core.component.DataComponents.ITEM_MODEL;
import static net.minecraft.network.chat.Component.literal;
import static net.minecraft.network.chat.TextColor.AQUA;
import static net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND;
import static net.minecraft.world.entity.EquipmentSlot.HEAD;

public class VehicleService {

    public static final Component CAR_SYMBOL = literal("🚗").withColor(AQUA);
    public static final String CAR_MENU_START_BUTTON = "Motor an";
    public static final String CAR_MENU_LOCK_BUTTON = "Abschließen";

    private final List<String> pendingCarMenuButtons = new CopyOnWriteArrayList<>();

    private long lastCarMenuRequest = 0;

    private DialogScreen<?> latestCarMenuScreen;

    private Map<String, ClickEvent> latestCarMenuClickEvents = Map.of();

    /**
     * @return the entity the player is currently riding, if any
     */
    public Optional<Entity> getCurrentVehicle() {
        return player == null ? empty() : ofNullable(player.getVehicle());
    }

    /**
     * @return the outermost entity of the vehicle chain the player is sitting in, if any
     */
    public Optional<Entity> getCurrentRootVehicle() {
        return getCurrentVehicle().map(Entity::getRootVehicle);
    }

    /**
     * @param entity the entity carrying the car model displays as passengers
     *
     * @return the model id of the car (e.g. {@code uc_car_doj_limousine}), if the entity is a model car
     */
    public Optional<String> getCarModelId(@NotNull Entity entity) {
        return entity.getPassengers().stream()
                .filter(ItemDisplay.class::isInstance)
                .map(passenger -> passenger.getSlot(0))
                .filter(Objects::nonNull)
                .map(slotAccess -> slotAccess.get().get(ITEM_MODEL))
                .filter(Objects::nonNull)
                .filter(identifier -> identifier.getNamespace().equals("nexo") && identifier.getPath().startsWith("uc_car_"))
                .map(Identifier::getPath)
                .findFirst();
    }

    /**
     * Presses the offhand key, which opens the car menu dialog. As soon as the dialog is open, the buttons with the
     * given hover titles are clicked and the dialog is closed.
     *
     * @param buttonHoverTitles the hover titles of the buttons to click, in order
     */
    public void openCarMenuAndClick(Collection<String> buttonHoverTitles) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) {
            return;
        }

        // starting to ride can be reported more than once, but the menu must only be opened once
        if (currentTimeMillis() - this.lastCarMenuRequest < 3000) {
            return;
        }

        this.lastCarMenuRequest = currentTimeMillis();
        this.pendingCarMenuButtons.clear();
        this.pendingCarMenuButtons.addAll(buttonHoverTitles);

        connection.send(new ServerboundPlayerActionPacket(SWAP_ITEM_WITH_OFFHAND, ZERO, DOWN));

        // give up if the menu does not open
        utilService.delayedAction(this.pendingCarMenuButtons::clear, 3000);
    }

    /**
     * Remembers the car menu that was opened last and clicks the pending buttons shortly after, so a menu that is
     * replaced by another one in the meantime does not break the click.
     *
     * @param screen the opened car menu screen
     * @param clickEventsByHoverTitle the click events of the clickable texts of the menu by their hover titles
     */
    public void handleCarMenuOpened(DialogScreen<?> screen, Map<String, ClickEvent> clickEventsByHoverTitle) {
        this.latestCarMenuScreen = screen;
        this.latestCarMenuClickEvents = clickEventsByHoverTitle;

        if (!this.pendingCarMenuButtons.isEmpty()) {
            utilService.delayedAction(this::clickNextPendingCarMenuButton, 150);
        }
    }

    private void clickNextPendingCarMenuButton() {
        if (this.pendingCarMenuButtons.isEmpty()) {
            return;
        }

        DialogScreen<?> dialogScreen = this.latestCarMenuScreen;
        if (dialogScreen == null || Minecraft.getInstance().gui.screen() != dialogScreen) {
            LOGGER.debug("[dialog] car menu is not open (anymore), cannot click {}", this.pendingCarMenuButtons);
            return;
        }

        while (!this.pendingCarMenuButtons.isEmpty()) {
            String buttonHoverTitle = this.pendingCarMenuButtons.removeFirst();

            // the lock state was read from the menu
            if (buttonHoverTitle.equals(CAR_MENU_LOCK_BUTTON) && storage.isCarLocked()) {
                LOGGER.debug("[dialog] car is already locked, skipping '{}'", buttonHoverTitle);
                continue;
            }

            ClickEvent clickEvent = this.latestCarMenuClickEvents.get(buttonHoverTitle);
            if (clickEvent == null) {
                LOGGER.debug("[dialog] button '{}' not available, skipping", buttonHoverTitle);
                continue;
            }

            // only one button per menu, because the server replaces the menu after every action
            LOGGER.debug("[dialog] click '{}'", buttonHoverTitle);
            dialogScreen.runAction(Optional.of(clickEvent));

            if (this.pendingCarMenuButtons.isEmpty()) {
                dialogScreen.onClose();
            } else {
                // the next button is clicked as soon as the menu is opened again, give up if it is not
                utilService.delayedAction(this.pendingCarMenuButtons::clear, 3000);
            }

            return;
        }

        // nothing left to click
        dialogScreen.onClose();
    }

    /**
     * Prints everything that could identify the vehicle of the player (entity types, names, tags, models) into the chat.
     */
    public void printCurrentVehicle() {
        Optional<Entity> rootVehicleOptional = getCurrentRootVehicle();
        if (rootVehicleOptional.isEmpty()) {
            messageService.sendModMessage("Du sitzt in keinem Fahrzeug.", false);
            return;
        }

        List<String> lines = new ArrayList<>();
        boolean isInCar = getCurrentVehicle().filter(vehicle -> isCarEntity(vehicle) || findCarOfSeat(vehicle).isPresent()).isPresent();
        lines.add("isInCar: " + isInCar);
        boolean isDriver = getCurrentVehicle().filter(this::isCarEntity).isPresent();
        lines.add("isDriver: " + isDriver);
        lines.add("carModelId: " + getCurrentVehicle().flatMap(this::findCarOfSeat).flatMap(this::getCarModelId).orElse("-"));

        Entity vehicle = player.getVehicle();
        lines.add("vehicle: " + describeEntity(vehicle));

        Entity rootVehicle = rootVehicleOptional.get();
        lines.add("rootVehicle: " + describeEntity(rootVehicle));

        collectPassengers(rootVehicle, 1, lines);

        lines.forEach(line -> messageService.sendModMessage(line, false));
    }

    /**
     * @param entity the entity to describe
     *
     * @return a one-line description with type, name, tags and model information of the entity
     */
    private @NonNull String describeEntity(@NotNull Entity entity) {
        StringBuilder stringBuilder = new StringBuilder(entity.getClass().getSimpleName())
                .append("[type=").append(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()))
                .append(", id=").append(entity.getId());

        if (entity.hasCustomName()) {
            stringBuilder.append(", customName=").append(entity.getCustomName().getString());
        }

        if (!entity.entityTags().isEmpty()) {
            stringBuilder.append(", tags=").append(entity.entityTags());
        }

        getModelItemStack(entity)
                .filter(itemStack -> !itemStack.isEmpty())
                .ifPresent(itemStack -> stringBuilder.append(", model=").append(describeItemStack(itemStack)));

        return stringBuilder.append("]").toString();
    }

    private Optional<ItemStack> getModelItemStack(Entity entity) {
        if (entity instanceof ItemDisplay itemDisplay) {
            return Optional.of(itemDisplay.getSlot(0).get());
        }

        if (entity instanceof LivingEntity livingEntity) {
            return Optional.of(livingEntity.getItemBySlot(HEAD));
        }

        return empty();
    }

    private @NonNull String describeItemStack(@NotNull ItemStack itemStack) {
        StringBuilder stringBuilder = new StringBuilder(BuiltInRegistries.ITEM.getKey(itemStack.getItem()).toString());

        ofNullable(itemStack.get(ITEM_MODEL))
                .ifPresent(itemModel -> stringBuilder.append(" item_model=").append(itemModel));

        ofNullable(itemStack.get(CUSTOM_MODEL_DATA))
                .ifPresent(customModelData -> stringBuilder.append(" custom_model_data=").append(customModelData));

        ofNullable(itemStack.get(CUSTOM_DATA))
                .ifPresent(customData -> stringBuilder.append(" custom_data=").append(customData));

        return stringBuilder.toString();
    }

    private void collectPassengers(@NotNull Entity entity, int depth, List<String> lines) {
        for (Entity passenger : entity.getPassengers()) {
            lines.add("  ".repeat(depth) + "passenger: " + describeEntity(passenger) + (passenger.equals(player) ? " <- you" : ""));
            collectPassengers(passenger, depth + 1, lines);
        }
    }

    /**
     * Cars are either real minecarts or models. A model car consists of an armor stand (the seat) with item display
     * passengers, whose item model is {@code nexo:uc_car_*}.
     *
     * @param entity the entity to check
     *
     * @return {@code true} if the entity is a car
     */
    private boolean isCarEntity(Entity entity) {
        return getCarModelId(entity).isPresent();
    }

    /**
     * Passenger seats are separate armor stands without any model, so the car is found by proximity.
     *
     * @param seat the seat the player sits in
     *
     * @return the driver seat of the nearest car within 5 blocks, if any
     */
    private Optional<Entity> findCarOfSeat(@NotNull Entity seat) {
        if (isCarEntity(seat)) {
            return Optional.of(seat);
        }

        return seat.level().getEntitiesOfClass(ArmorStand.class, seat.getBoundingBox().inflate(5)).stream()
                .filter(armorStand -> getCarModelId(armorStand).isPresent())
                .min(comparingDouble(armorStand -> armorStand.distanceToSqr(seat)))
                .map(Entity.class::cast);
    }
}
