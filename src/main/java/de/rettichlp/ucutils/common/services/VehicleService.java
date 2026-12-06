package de.rettichlp.ucutils.common.services;

import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import static net.minecraft.core.component.DataComponents.ITEM_MODEL;
import static net.minecraft.network.chat.Component.literal;
import static net.minecraft.network.chat.TextColor.AQUA;

public class VehicleService {

    public static final Component CAR_SYMBOL = literal("🚗").withColor(AQUA);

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
}
