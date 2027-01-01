package pl.sprzedazauto;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class SprzedazAutoClient implements ClientModInitializer {
    private static final String SOLD_MESSAGE = "Przedmiot na rynku został sprzedany!";
    private static KeyBinding openGuiKey;
    private static boolean enabled = true;
    private static int price = 900;
    private static int messageCooldownTicks = 0;

    @Override
    public void onInitializeClient() {
        Config.load();
        enabled = Config.enabled;
        price = Config.price;

        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.sprzedaz_auto.open",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_G,
                KeyBinding.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (messageCooldownTicks > 0) messageCooldownTicks--;
            while (openGuiKey.wasPressed()) {
                client.setScreen(new SettingsScreen());
            }
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> checkMessage(message.getString()));
        ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, params, receptionTimestamp) ->
                checkMessage(message.getString()));
    }

    private static void checkMessage(String message) {
        if (!enabled || message == null || !message.contains(SOLD_MESSAGE)) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.getNetworkHandler() == null) return;

        // Krótka blokada zapobiega podwójnemu wysłaniu, gdy serwer wyświetli
        // to samo potwierdzenie jednocześnie jako wiadomość i tekst gry.
        if (messageCooldownTicks > 0) return;
        messageCooldownTicks = 20;
        client.execute(() -> {
            if (client.getNetworkHandler() != null) {
                client.getNetworkHandler().sendChatCommand("wystaw 1 " + price);
            }
        });
    }

    static void save() {
        Config.enabled = enabled;
        Config.price = price;
        Config.save();
    }

    private static class SettingsScreen extends Screen {
        private TextFieldWidget priceField;
        private ButtonWidget toggleButton;

        protected SettingsScreen() {
            super(Text.literal("Sprzedaz Auto"));
        }

        @Override
        protected void init() {
            int center = this.width / 2;
            this.priceField = new TextFieldWidget(this.textRenderer, center - 100, this.height / 2 - 35,
                    200, 20, Text.literal("Cena"));
            this.priceField.setText(Integer.toString(price));
            this.priceField.setMaxLength(9);
            this.addDrawableChild(priceField);

            this.toggleButton = this.addDrawableChild(ButtonWidget.builder(
                    toggleText(), button -> {
                        enabled = !enabled;
                        button.setMessage(toggleText());
                        save();
                    }).dimensions(center - 100, this.height / 2, 200, 20).build());

            this.addDrawableChild(ButtonWidget.builder(Text.literal("Zapisz i zamknij"), button -> {
                try {
                    int parsed = Integer.parseInt(priceField.getText().trim());
                    if (parsed < 1) throw new NumberFormatException();
                    price = parsed;
                    save();
                    this.close();
                } catch (NumberFormatException ex) {
                    priceField.setText(Integer.toString(price));
                }
            }).dimensions(center - 100, this.height / 2 + 30, 200, 20).build());
        }

        private Text toggleText() {
            return Text.literal("Mod: " + (enabled ? "WŁĄCZONY" : "WYŁĄCZONY"));
        }

        @Override
        public void render(net.minecraft.client.gui.DrawContext context, int mouseX, int mouseY, float delta) {
            this.renderBackground(context, mouseX, mouseY, delta);
            context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, this.height / 2 - 75, 0xFFFFFF);
            context.drawTextWithShadow(this.textRenderer, Text.literal("Cena wystawienia:"), this.width / 2 - 100, this.height / 2 - 49, 0xFFFFFF);
            super.render(context, mouseX, mouseY, delta);
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }
}
