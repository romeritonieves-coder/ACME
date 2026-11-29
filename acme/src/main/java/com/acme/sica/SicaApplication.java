package com.acme.sica;

import com.acme.sica.config.DatabaseSeedTool;
import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.view.DesktopTheme;
import com.acme.sica.view.LoginFrame;
import com.formdev.flatlaf.FlatDarkLaf;

import javax.imageio.ImageIO;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Font;
import java.awt.Image;
import java.awt.Taskbar;
import java.io.IOException;
import java.net.URL;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class SicaApplication {
    private static final Logger LOGGER = Logger.getLogger(SicaApplication.class.getName());
    private static final String APP_ICON_RESOURCE = "/img/logo-acme.png";

    private SicaApplication() {
    }

    public static void main(String[] args) {
        if (args != null && args.length > 0 && "--seed".equalsIgnoreCase(args[0])) {
            try {
                DatabaseSeedTool.main(new String[0]);
                return;
            } catch (Exception ex) {
                LOGGER.log(Level.SEVERE, "Error executing SQL seed.", ex);
                throw new IllegalStateException("No fue posible poblar sica_db.", ex);
            }
        }
        FlatDarkLaf.setup();
        configureTheme();
        Image appIcon = loadOfficialAppIcon();
        applyTaskbarIcon(appIcon);

        SwingUtilities.invokeLater(() -> {
            try {
                LoginFrame loginFrame = new LoginFrame(new SicaApplicationContext());
                if (appIcon != null) {
                    loginFrame.setIconImage(appIcon);
                }
                loginFrame.setVisible(true);
            } catch (RuntimeException failure) {
                LOGGER.log(Level.SEVERE, "Could not start SICA Desktop.", failure);
                JOptionPane.showMessageDialog(null,
                        "No fue posible iniciar SICA. Verifique la conexión y la configuración de la base de datos.\n"
                                + failure.getMessage(),
                        "Error de inicio", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    public static Image loadOfficialAppIcon() {
        Image squareIcon = DesktopTheme.windowIconImage();
        if (squareIcon != null) {
            return squareIcon;
        }
        try {
            URL resource = SicaApplication.class.getResource(APP_ICON_RESOURCE);
            if (resource != null) {
                return ImageIO.read(resource);
            }
        } catch (IOException ex) {
            LOGGER.log(Level.WARNING, "Could not load application icon: " + APP_ICON_RESOURCE, ex);
        }
        return null;
    }

    private static void applyTaskbarIcon(Image appIcon) {
        if (appIcon == null || !Taskbar.isTaskbarSupported()) {
            return;
        }
        try {
            Taskbar taskbar = Taskbar.getTaskbar();
            if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) {
                taskbar.setIconImage(appIcon);
            }
        } catch (UnsupportedOperationException | SecurityException ignored) {
            // Algunos entornos Linux/Windows no exponen Taskbar.Feature.ICON_IMAGE
        }
    }

    private static void configureTheme() {
        UIManager.put("defaultFont", new Font("Segoe UI", Font.PLAIN, 13));
        UIManager.put("Panel.background", DesktopTheme.BACKGROUND);
        UIManager.put("OptionPane.background", DesktopTheme.BACKGROUND_SECONDARY);
        UIManager.put("OptionPane.messageForeground", DesktopTheme.TEXT);
        UIManager.put("Viewport.background", DesktopTheme.BACKGROUND);
        UIManager.put("ScrollPane.background", DesktopTheme.BACKGROUND);
        UIManager.put("ScrollBarUI", com.acme.sica.view.components.ModernScrollBarUI.class.getName());
        UIManager.put("TabbedPane.background", DesktopTheme.PANEL_SOLID);
        UIManager.put("TabbedPane.foreground", DesktopTheme.TEXT);
        UIManager.put("TabbedPane.selectedBackground", DesktopTheme.PANEL_HOVER_SOLID);
        UIManager.put("TabbedPane.underlineColor", DesktopTheme.PRIMARY);

        UIManager.put("Table.background", DesktopTheme.PANEL_SOLID);
        UIManager.put("Table.alternateRowColor", DesktopTheme.PANEL_HOVER_SOLID);
        UIManager.put("Table.foreground", DesktopTheme.TEXT);
        UIManager.put("Table.selectionBackground", new Color(0xD9, 0x5D, 0x39, 110));
        UIManager.put("Table.selectionForeground", DesktopTheme.TEXT);
        UIManager.put("TableHeader.background", DesktopTheme.BACKGROUND_SECONDARY);
        UIManager.put("TableHeader.foreground", DesktopTheme.MUTED);

        UIManager.put("Component.focusColor", DesktopTheme.PRIMARY);
        UIManager.put("Component.borderColor", DesktopTheme.BORDER);
        UIManager.put("Component.focusedBorderColor", DesktopTheme.PRIMARY);
        UIManager.put("Button.arc", 10);
        UIManager.put("Component.arc", 10);
        UIManager.put("TextComponent.arc", 10);

        UIManager.put("Button.background", DesktopTheme.PANEL_HOVER_SOLID);
        UIManager.put("Button.foreground", DesktopTheme.TEXT);
        UIManager.put("Button.hoverBackground", new Color(0x32, 0x2E, 0x47));
        UIManager.put("Button.borderColor", DesktopTheme.BORDER);

        UIManager.put("Label.foreground", DesktopTheme.TEXT);
        UIManager.put("TextField.background", DesktopTheme.INPUT_BG);
        UIManager.put("TextField.foreground", DesktopTheme.TEXT);
        UIManager.put("TextField.caretForeground", DesktopTheme.PRIMARY);
        UIManager.put("TextField.placeholderForeground", DesktopTheme.MUTED);
        UIManager.put("PasswordField.background", DesktopTheme.INPUT_BG);
        UIManager.put("PasswordField.foreground", DesktopTheme.TEXT);
        UIManager.put("PasswordField.caretForeground", DesktopTheme.PRIMARY);
        UIManager.put("TextArea.background", DesktopTheme.INPUT_BG);
        UIManager.put("TextArea.foreground", DesktopTheme.TEXT);
        UIManager.put("ComboBox.background", DesktopTheme.INPUT_BG);
        UIManager.put("ComboBox.foreground", DesktopTheme.TEXT);
        UIManager.put("ComboBox.popupBackground", DesktopTheme.PANEL_SOLID);
        UIManager.put("ComboBox.selectionBackground", DesktopTheme.PRIMARY);
        UIManager.put("ComboBox.selectionForeground", DesktopTheme.TEXT);
    }
}
