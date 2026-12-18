package kittens.client;

import java.io.IOException;
import java.util.function.Consumer;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import kittens.client.menu.ArsenalMenu;
import kittens.client.menu.SettingsMenu;
import kittens.client.render.AssetManager;
import kittens.common.GameConfig;
import kittens.common.map.TileMap;
import kittens.common.net.transport.TcpTransport;
import kittens.common.weapon.WeaponFactory;
import kittens.server.Server;

/** Coordinates the arsenal, game and settings screens (Mediator pattern). EDT only. */
public final class GameScreenMediator {
  private final JFrame frame = new JFrame("Kittens");
  private final AssetManager menuAssets = new AssetManager();
  private final String host;
  private ArsenalMenu arsenal;
  private Client game;
  private SettingsMenu settings;
  private JComponent returnTo;

  GameScreenMediator(String host) {
    this.host = host;
  }

  void start() {
    arsenal = new ArsenalMenu(menuAssets, Client.windowSize(), host, this::join);
    arsenal.onSettings(this::openSettingsFromArsenal);
    frame.setContentPane(arsenal);
    frame.pack();
    frame.setResizable(false);
    frame.setLocationRelativeTo(null);
    frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
    frame.setVisible(true);
    arsenal.requestFocusInWindow();
  }

  private void openSettingsFromArsenal() {
    if (frame.getContentPane() == arsenal) {
      showSettings(arsenal, menuAssets, false);
    }
  }

  void openSettingsFromGame(Client source, AssetManager assets) {
    if (source == game && frame.getContentPane() == source) {
      source.settingsOpened();
      showSettings(source, assets, true);
    }
  }

  private void showSettings(JComponent origin, AssetManager assets, boolean inGame) {
    returnTo = origin;
    settings = new SettingsMenu(Client.windowSize(), assets, inGame, this::returnFromSettings);
    show(settings);
  }

  private void returnFromSettings() {
    if (settings == null || frame.getContentPane() != settings) {
      return;
    }
    JComponent destination = returnTo;
    settings = null;
    returnTo = null;
    frame.setContentPane(destination);
    frame.revalidate();
    frame.repaint();
    if (destination instanceof Client playing) {
      playing.settingsClosed();
    }
    destination.requestFocusInWindow();
  }

  /** Joining waits for the server's map off the EDT, then hands the result back to it. */
  private void join(WeaponFactory family, boolean offline, boolean scripted,
      Consumer<String> fail) {
    Thread joiner = new Thread(() -> {
      GameClient net = null;
      try {
        if (scripted) {
          Server.getInstance().useMapScript(GameConfig.MAP_SCRIPT_RESOURCE);
        }
        net = new GameClient(offline
            ? Server.getInstance().loopback().connect()
            : TcpTransport.connect(host, GameConfig.PORT));
        net.start(family);
        TileMap level = net.awaitMap(5000);
        GameClient joined = net;
        SwingUtilities.invokeLater(() -> {
          game = new Client(joined, level, family, this);
          show(game);
        });
      } catch (IOException e) {
        String where = offline ? "the offline server" : host + ":" + GameConfig.PORT;
        SwingUtilities.invokeLater(() -> fail.accept("Cannot reach " + where));
      } catch (InterruptedException | IllegalStateException | IllegalArgumentException e) {
        if (net != null) {
          net.close(); // otherwise the server keeps an idle kitten for a client that gave up
        }
        SwingUtilities.invokeLater(() -> fail.accept("The server did not send a level"));
      }
    }, "client-join");
    joiner.setDaemon(true);
    joiner.start();
  }

  private void show(JComponent screen) {
    frame.setContentPane(screen);
    frame.revalidate();
    frame.repaint();
    screen.requestFocusInWindow();
  }
}
