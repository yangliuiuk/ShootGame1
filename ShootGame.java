
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Random;
import java.util.Timer;
import java.util.TimerTask;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JPanel;

import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

public class ShootGame extends JPanel {

    // ==========================================================
    // GameConfig: ALL TUNABLE PARAMETERS LIVE HERE
    // ==========================================================
    public static final class GameConfig {

        // Window / panel
        public static final int WIDTH = 400;
        public static final int HEIGHT = 654;
        public static final String WINDOW_TITLE = "Fly";

        // Optional window icon (set to null to disable)
        public static final String WINDOW_ICON_PATH = "images/icon.jpg";

        // Game loop
        // Target FPS = 1000 / INTERVAL_MS  (e.g., 10ms => 100 FPS)
        public static final int INTERVAL_MS = 1000 / 100;

        // Spawn / shooting rhythm (in ticks)
        public static final int SPAWN_EVERY_N_TICKS = 40; // smaller => more enemies
        public static final int SHOOT_EVERY_N_TICKS = 30; // smaller => faster shooting

        // Random spawn probability
        public static final int SPAWN_RANDOM_RANGE = 20;
        public static final int BEE_THRESHOLD = 4; // higher => more bees (more rewards)

        // UI
        public static final int SCORE_FONT_SIZE = 22;
        public static final int HUD_X = 10;
        public static final int HUD_Y_SCORE = 25;
        public static final int HUD_LINE_GAP = 20;
        public static final int HUD_COLOR_HEX = 0xFF0000;

        // Hero
        public static final int HERO_INIT_X = 150;
        public static final int HERO_INIT_Y = 400;
        public static final int HERO_INIT_LIFE = 3;
        public static final int HERO_INIT_DOUBLE_FIRE = 0;

        // Double-fire
        public static final int DOUBLE_FIRE_DURATION_TICKS = 40; // how long double fire lasts
        public static final boolean DOUBLE_FIRE_DECAYS = true;   // false => double fire never decreases once gained

        // Shooting geometry
        public static final int BULLET_Y_OFFSET = 20; // bullet spawn y offset above hero
        // Bullet x offsets are based on hero width (width/4 and 3*width/4) like original

        // Animation
        public static final int HERO_ANIM_FRAME_DIV = 10; // larger => slower animation

        // Speeds
        public static final int AIRPLANE_SPEED = 3; // enemy falling speed
        public static final int BEE_X_SPEED = 1;
        public static final int BEE_Y_SPEED = 2;
        public static final int BULLET_SPEED = 3;

        // Scores
        public static final int AIRPLANE_SCORE = 5;

        private GameConfig() {}
    }

    // ==========================================================
    // Images (loaded from classpath under same package folder)
    // ==========================================================
    public static BufferedImage background;
    public static BufferedImage start;
    public static BufferedImage airplane;
    public static BufferedImage bee;
    public static BufferedImage bullet;
    public static BufferedImage hero0;
    public static BufferedImage hero1;
    public static BufferedImage pause;
    public static BufferedImage gameover;

    static { // static block: initialize image resources
        try {
            background = ImageIO.read(ShootGame.class.getResource("background.png"));
            start = ImageIO.read(ShootGame.class.getResource("start.png"));
            airplane = ImageIO.read(ShootGame.class.getResource("airplane.png"));
            bee = ImageIO.read(ShootGame.class.getResource("bee.png"));
            bullet = ImageIO.read(ShootGame.class.getResource("bullet.png"));
            hero0 = ImageIO.read(ShootGame.class.getResource("hero0.png"));
            hero1 = ImageIO.read(ShootGame.class.getResource("hero1.png"));
            pause = ImageIO.read(ShootGame.class.getResource("pause.png"));
            gameover = ImageIO.read(ShootGame.class.getResource("gameover.png"));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ==========================================================
    // Game state
    // ==========================================================
    /** Current game state: START, RUNNING, PAUSE, GAME_OVER */
    private int state;
    private static final int START = 0;
    private static final int RUNNING = 1;
    private static final int PAUSE = 2;
    private static final int GAME_OVER = 3;

    private int score = 0;
    private Timer timer;

    private FlyingObject[] flyings = {};
    private Bullet[] bullets = {};
    private Hero hero = new Hero();

    // ==========================================================
    // Rendering
    // ==========================================================
    @Override
    public void paint(Graphics g) {
        g.drawImage(background, 0, 0, null);
        paintHero(g);
        paintBullets(g);
        paintFlyingObjects(g);
        paintScore(g);
        paintState(g);
    }

    private void paintHero(Graphics g) {
        g.drawImage(hero.getImage(), hero.getX(), hero.getY(), null);
    }

    private void paintBullets(Graphics g) {
        for (Bullet b : bullets) {
            g.drawImage(b.getImage(), b.getX() - b.getWidth() / 2, b.getY(), null);
        }
    }

    private void paintFlyingObjects(Graphics g) {
        for (FlyingObject f : flyings) {
            g.drawImage(f.getImage(), f.getX(), f.getY(), null);
        }
    }

    private void paintScore(Graphics g) {
        int x = GameConfig.HUD_X;
        int y = GameConfig.HUD_Y_SCORE;

        Font font = new Font(Font.SANS_SERIF, Font.BOLD, GameConfig.SCORE_FONT_SIZE);
        g.setColor(new Color(GameConfig.HUD_COLOR_HEX));
        g.setFont(font);

        g.drawString("SCORE:" + score, x, y);
        y += GameConfig.HUD_LINE_GAP;
        g.drawString("LIFE:" + hero.getLife(), x, y);
    }

    private void paintState(Graphics g) {
        switch (state) {
            case START:
                g.drawImage(start, 0, 0, null);
                break;
            case PAUSE:
                g.drawImage(pause, 0, 0, null);
                break;
            case GAME_OVER:
                g.drawImage(gameover, 0, 0, null);
                break;
            default:
                break;
        }
    }

    // ==========================================================
    // Main
    // ==========================================================
    public static void main(String[] args) {
        JFrame frame = new JFrame(GameConfig.WINDOW_TITLE);
        ShootGame game = new ShootGame();
        frame.add(game);

        frame.setSize(GameConfig.WIDTH, GameConfig.HEIGHT);
        frame.setAlwaysOnTop(true);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // Optional icon
        if (GameConfig.WINDOW_ICON_PATH != null) {
            frame.setIconImage(new ImageIcon(GameConfig.WINDOW_ICON_PATH).getImage());
        }

        frame.setLocationRelativeTo(null);
        frame.setVisible(true);

        game.action();
    }

    // ==========================================================
    // Game loop & input
    // ==========================================================
    public void action() {
        MouseAdapter l = new MouseAdapter() {

            @Override
            public void mouseMoved(MouseEvent e) {
                if (state == RUNNING) {
                    hero.moveTo(e.getX(), e.getY());
                }
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                if (state == PAUSE) state = RUNNING;
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (state == RUNNING) state = PAUSE;
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                switch (state) {
                    case START:
                        state = RUNNING;
                        break;
                    case GAME_OVER:
                        flyings = new FlyingObject[0];
                        bullets = new Bullet[0];
                        hero = new Hero();
                        score = 0;
                        state = START;
                        break;
                    default:
                        break;
                }
            }
        };

        this.addMouseListener(l);
        this.addMouseMotionListener(l);

        // --- ESC to exit (with confirmation) ---
        this.setFocusable(true);
        this.requestFocusInWindow(); // try to grab focus so key events work

        this.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {

                    // Pause the game while the dialog is open (optional but nicer)
                    int prevState = state;
                    if (state == RUNNING) state = PAUSE;

                    // Show confirm dialog on Swing UI thread
                    SwingUtilities.invokeLater(() -> {
                        int choice = JOptionPane.showConfirmDialog(
                                ShootGame.this,
                                "Do you want to exit the game?",
                                "Exit",
                                JOptionPane.YES_NO_OPTION,
                                JOptionPane.QUESTION_MESSAGE
                        );

                        if (choice == JOptionPane.YES_OPTION) {
                            System.exit(0);
                        } else {
                            // Continue game: restore previous state
                            state = prevState;
                            // Re-focus so ESC works next time
                            ShootGame.this.requestFocusInWindow();
                        }
                    });
                }
            }
        });

        timer = new Timer();
        timer.schedule(new TimerTask() {
            @Override
            public void run() {
                if (state == RUNNING) {
                    enterAction();
                    stepAction();
                    shootAction();
                    bangAction();
                    outOfBoundsAction();
                    checkGameOverAction();
                }
                repaint();
            }
        }, GameConfig.INTERVAL_MS, GameConfig.INTERVAL_MS);
    }

    private int flyEnteredIndex = 0;

    private void enterAction() {
        flyEnteredIndex++;
        if (flyEnteredIndex % GameConfig.SPAWN_EVERY_N_TICKS == 0) {
            FlyingObject obj = nextOne();
            flyings = Arrays.copyOf(flyings, flyings.length + 1);
            flyings[flyings.length - 1] = obj;
        }
    }

    private void stepAction() {
        for (FlyingObject f : flyings) f.step();
        for (Bullet b : bullets) b.step();
        hero.step();
    }

    private int shootIndex = 0;

    private void shootAction() {
        shootIndex++;
        if (shootIndex % GameConfig.SHOOT_EVERY_N_TICKS == 0) {
            Bullet[] bs = hero.shoot();
            bullets = Arrays.copyOf(bullets, bullets.length + bs.length);
            System.arraycopy(bs, 0, bullets, bullets.length - bs.length, bs.length);
        }
    }

    private void bangAction() {
        for (Bullet b : bullets) bang(b);
    }

    private void outOfBoundsAction() {
        int idx = 0;
        FlyingObject[] flyingLives = new FlyingObject[flyings.length];
        for (FlyingObject f : flyings) {
            if (!f.outOfBounds()) flyingLives[idx++] = f;
        }
        flyings = Arrays.copyOf(flyingLives, idx);

        idx = 0;
        Bullet[] bulletLives = new Bullet[bullets.length];
        for (Bullet b : bullets) {
            if (!b.outOfBounds()) bulletLives[idx++] = b;
        }
        bullets = Arrays.copyOf(bulletLives, idx);
    }

    private void checkGameOverAction() {
        if (isGameOver()) state = GAME_OVER;
    }

    private boolean isGameOver() {
        for (int i = 0; i < flyings.length; i++) {
            int hitIndex = -1;
            FlyingObject obj = flyings[i];

            if (hero.hit(obj)) {
                hero.subtractLife();
                hero.setDoubleFire(0);
                hitIndex = i;
            }

            if (hitIndex != -1) {
                FlyingObject t = flyings[hitIndex];
                flyings[hitIndex] = flyings[flyings.length - 1];
                flyings[flyings.length - 1] = t;
                flyings = Arrays.copyOf(flyings, flyings.length - 1);
            }
        }
        return hero.getLife() <= 0;
    }

    private void bang(Bullet bullet) {
        int hitIndex = -1;
        for (int i = 0; i < flyings.length; i++) {
            if (flyings[i].shootBy(bullet)) {
                hitIndex = i;
                break;
            }
        }

        if (hitIndex != -1) {
            FlyingObject one = flyings[hitIndex];

            FlyingObject temp = flyings[hitIndex];
            flyings[hitIndex] = flyings[flyings.length - 1];
            flyings[flyings.length - 1] = temp;

            flyings = Arrays.copyOf(flyings, flyings.length - 1);

            if (one instanceof Enemy) {
                Enemy e = (Enemy) one;
                score += e.getScore();
            } else {
                Award a = (Award) one;
                int type = a.getType();
                switch (type) {
                    case Award.DOUBLE_FIRE:
                        hero.addDoubleFire();
                        break;
                    case Award.LIFE:
                        hero.addLife();
                        break;
                    default:
                        break;
                }
            }
        }
    }

    public static FlyingObject nextOne() {
        Random random = new Random();
        int type = random.nextInt(GameConfig.SPAWN_RANDOM_RANGE);
        if (type < GameConfig.BEE_THRESHOLD) return new Bee();
        return new Airplane();
    }

    // ==========================================================
    // Single-file classes/interfaces
    // ==========================================================

    interface Award {
        int DOUBLE_FIRE = 0;
        int LIFE = 1;
        int getType();
    }

    interface Enemy {
        int getScore();
    }

    static abstract class FlyingObject {
        protected int x;
        protected int y;
        protected int width;
        protected int height;
        protected BufferedImage image;

        public int getX() { return x; }
        public int getY() { return y; }
        public int getWidth() { return width; }
        public int getHeight() { return height; }
        public BufferedImage getImage() { return image; }

        public abstract boolean outOfBounds();
        public abstract void step();

        public boolean shootBy(Bullet bullet) {
            int bx = bullet.x;
            int by = bullet.y;
            return this.x < bx && bx < this.x + width &&
                    this.y < by && by < this.y + height;
        }
    }

    static class Airplane extends FlyingObject implements Enemy {
        private int speed = GameConfig.AIRPLANE_SPEED;

        public Airplane() {
            this.image = ShootGame.airplane;
            width = image.getWidth();
            height = image.getHeight();
            y = -height;

            Random rand = new Random();
            x = rand.nextInt(GameConfig.WIDTH - width);
        }

        @Override
        public int getScore() {
            return GameConfig.AIRPLANE_SCORE;
        }

        @Override
        public boolean outOfBounds() {
            return y > GameConfig.HEIGHT;
        }

        @Override
        public void step() {
            y += speed;
        }
    }

    static class Bee extends FlyingObject implements Award {
        private int xSpeed = GameConfig.BEE_X_SPEED;
        private int ySpeed = GameConfig.BEE_Y_SPEED;
        private int awardType;

        public Bee() {
            this.image = ShootGame.bee;
            width = image.getWidth();
            height = image.getHeight();
            y = -height;

            Random rand = new Random();
            x = rand.nextInt(GameConfig.WIDTH - width);
            awardType = rand.nextInt(2); // 0 or 1
        }

        @Override
        public int getType() {
            return awardType;
        }

        @Override
        public boolean outOfBounds() {
            return y > GameConfig.HEIGHT;
        }

        @Override
        public void step() {
            x += xSpeed;
            y += ySpeed;

            if (x > GameConfig.WIDTH - width) xSpeed = -1;
            if (x < 0) xSpeed = 1;
        }
    }

    static class Bullet extends FlyingObject {
        private int speed = GameConfig.BULLET_SPEED;

        public Bullet(int x, int y) {
            this.x = x;
            this.y = y;
            this.image = ShootGame.bullet;
            this.width = image.getWidth();
            this.height = image.getHeight();
        }

        @Override
        public void step() {
            y -= speed;
        }

        @Override
        public boolean outOfBounds() {
            return y < -height;
        }
    }

    static class Hero extends FlyingObject {
        private BufferedImage[] images = {};
        private int index = 0;

        private int doubleFire;
        private int life;

        public Hero() {
            life = GameConfig.HERO_INIT_LIFE;
            doubleFire = GameConfig.HERO_INIT_DOUBLE_FIRE;

            images = new BufferedImage[]{ShootGame.hero0, ShootGame.hero1};
            image = ShootGame.hero0;

            width = image.getWidth();
            height = image.getHeight();
            x = GameConfig.HERO_INIT_X;
            y = GameConfig.HERO_INIT_Y;
        }

        public void setDoubleFire(int doubleFire) {
            this.doubleFire = doubleFire;
        }

        public void addDoubleFire() {
            doubleFire = GameConfig.DOUBLE_FIRE_DURATION_TICKS;
        }

        public void addLife() {
            life++;
        }

        public void subtractLife() {
            life--;
        }

        public int getLife() {
            return life;
        }

        public void moveTo(int x, int y) {
            this.x = x - width / 2;
            this.y = y - height / 2;
        }

        @Override
        public boolean outOfBounds() {
            return false;
        }

        public Bullet[] shoot() {
            int xStep = width / 4;
            int yStep = GameConfig.BULLET_Y_OFFSET;

            boolean doubleMode = doubleFire > 0;
            if (doubleMode && GameConfig.DOUBLE_FIRE_DECAYS) {
                doubleFire--;
            }

            if (doubleMode) {
                return new Bullet[] {
                        new Bullet(x + xStep, y - yStep),
                        new Bullet(x + 3 * xStep, y - yStep)
                };
            } else {
                return new Bullet[] {
                        new Bullet(x + 2 * xStep, y - yStep)
                };
            }
        }

        @Override
        public void step() {
            if (images.length > 0) {
                image = images[index++ / GameConfig.HERO_ANIM_FRAME_DIV % images.length];
            }
        }

        public boolean hit(FlyingObject other) {
            int x1 = other.x - this.width / 2;
            int x2 = other.x + this.width / 2 + other.width;
            int y1 = other.y - this.height / 2;
            int y2 = other.y + this.height / 2 + other.height;

            int herox = this.x + this.width / 2;
            int heroy = this.y + this.height / 2;

            return herox > x1 && herox < x2 && heroy > y1 && heroy < y2;
        }
    }
}