package com.komkk.simplebreakout;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;

public class Main extends Game {
    // Basic state machine to handle menus, gameplay, and game over screens
    enum State { START, RUNNING, PAUSED, WON }
    State gameState = State.START;

    // Rendering tools: ShapeRenderer for primitives, SpriteBatch for textures/fonts
    ShapeRenderer shapeRenderer;
    SpriteBatch batch;
    BitmapFont font;
    Texture backgroundTexture, paddleTexture, ballTexture;
    
    // Audio: Music streams from disk (large files), Sound is loaded into RAM (short clips)
    Music menuMusic, gameMusic;
    Sound paddleSound, brickSound;
    
    // Physics objects defined as Rectangles for easy overlap (collision) checking
    Rectangle paddle, ball;
    float ballXSpeed, ballYSpeed;
    
    Array<Brick> bricks;
    Array<Particle> particles = new Array<>();
    
    boolean ballSticky = true; // Determines if the ball follows the paddle (before launch)
    float ballSpeedMagnitude = 380f;
    int score = 0;
    private final float HUD_HEIGHT = 50f; // Reserved space for the top score bar

    public static class Brick {
        Rectangle rect;
        Color color;
        public Brick(float x, float y, float width, float height, Color color) {
            this.rect = new Rectangle(x, y, width, height);
            this.color = color;
        }
    }

    public static class Particle {
        float x, y, vx, vy, life;
        Color color;
        public Particle(float x, float y, Color color) {
            this.x = x; this.y = y;
            // Random explosion direction
            this.vx = MathUtils.random(-200, 200);
            this.vy = MathUtils.random(-200, 200);
            this.life = 1.0f; // Opacity/Duration
            this.color = new Color(color);
        }
        public void update(float delta) {
            x += vx * delta;
            y += vy * delta;
            life -= delta * 2.5f; // Fades out over time
        }
    }

    @Override
    public void create() {
        // Initialize heavy resources once at startup
        shapeRenderer = new ShapeRenderer();
        batch = new SpriteBatch();
        font = new BitmapFont();
        font.getData().setScale(1.5f);
        
        backgroundTexture = new Texture(Gdx.files.internal("background.png"));
        paddleTexture = new Texture(Gdx.files.internal("paddle.png"));
        ballTexture = new Texture(Gdx.files.internal("ball.png"));
        
        menuMusic = Gdx.audio.newMusic(Gdx.files.internal("menu_music.mp3"));
        gameMusic = Gdx.audio.newMusic(Gdx.files.internal("game_music.mp3"));
        menuMusic.setLooping(true);
        gameMusic.setLooping(true);

        paddleSound = Gdx.audio.newSound(Gdx.files.internal("paddle_hit.mp3"));
        brickSound = Gdx.audio.newSound(Gdx.files.internal("brick_hit.mp3"));
        
        // Initial positions: Paddle centered, Ball dummy position (reset in initLevel)
        paddle = new Rectangle(Gdx.graphics.getWidth() / 2 - 50, 20, 100, 16);
        ball = new Rectangle(0, 0, 14, 14);
        
        initLevel();
        updateMusic();
    }

    private void updateMusic() {
        // Simple logic to toggle music streams based on game state
        if (gameState == State.RUNNING) {
            if (menuMusic.isPlaying()) menuMusic.stop();
            if (!gameMusic.isPlaying()) gameMusic.play();
        } else {
            if (gameMusic.isPlaying()) gameMusic.stop();
            if (!menuMusic.isPlaying()) menuMusic.play();
        }
    }

    private void initLevel() {
        bricks = new Array<>();
        particles.clear();
        int brickWidth = 58, brickHeight = 18, spacing = 8;
        float topLimit = Gdx.graphics.getHeight() - HUD_HEIGHT - spacing - brickHeight;
        
        Color[] rowColors = {Color.RED, Color.ORANGE, Color.YELLOW, Color.GREEN, Color.CYAN, Color.MAGENTA};
        int rowIndex = 0;

        // Grid generation for bricks
        for (int y = 300; y <= topLimit; y += brickHeight + spacing) {
            Color currentColor = rowColors[rowIndex % rowColors.length];
            for (int x = 60; x < Gdx.graphics.getWidth() - 60; x += brickWidth + spacing) {
                bricks.add(new Brick(x, y, brickWidth, brickHeight, currentColor));
            }
            rowIndex++;
        }
        score = 0;
        ballSticky = true;
    }

    @Override
    public void render() {
        input(); // Check for global keys (like Pause)
        
        // Clear screen with black before drawing new frame
        Gdx.gl.glClearColor(0, 0, 0, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        // Draw background first
        batch.begin();
        batch.setColor(0.4f, 0.4f, 0.4f, 1f); // Darken the background texture
        batch.draw(backgroundTexture, 0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        batch.setColor(Color.WHITE);
        batch.end();

        // Main State Dispatcher
        switch (gameState) {
            case START: 
                drawGameWorld(); 
                drawOverlay("GLOSSY BREAKOUT", "PRESS ENTER TO START\n\nCONTROLS: ARROWS TO MOVE, SPACE TO LAUNCH");
                if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
                    gameState = State.RUNNING;
                    updateMusic();
                }
                break;
            case RUNNING: 
                updateLogic(); // Move entities and check collisions
                drawGameWorld();
                if (bricks.size == 0) {
                    gameState = State.WON;
                    updateMusic();
                }
                break;
            case PAUSED: 
                drawGameWorld(); 
                drawOverlay("PAUSED", "PRESS P OR ESC TO RESUME\n\nARROWS: MOVE\nSPACE: LAUNCH BALL"); 
                break;
            case WON: 
                drawGameWorld(); 
                drawOverlay("YOU WIN!", "PRESS ENTER TO RESTART");
                if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) { 
                    initLevel(); 
                    gameState = State.RUNNING;
                    updateMusic();
                } 
                break;
        }
    }

    private void input() {
        if (Gdx.input.isKeyJustPressed(Input.Keys.P) || Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            if (gameState == State.RUNNING) gameState = State.PAUSED;
            else if (gameState == State.PAUSED) gameState = State.RUNNING;
            updateMusic();
        }
    }

    private void updateLogic() {
        float delta = Gdx.graphics.getDeltaTime();
        
        // Paddle movement: using delta ensures speed is consistent regardless of FPS
        if (Gdx.input.isKeyPressed(Input.Keys.LEFT)) paddle.x -= 480 * delta;
        if (Gdx.input.isKeyPressed(Input.Keys.RIGHT)) paddle.x += 480 * delta;
        paddle.x = MathUtils.clamp(paddle.x, 0, Gdx.graphics.getWidth() - paddle.width);

        if (ballSticky) {
            // Ball rests on the paddle
            ball.x = paddle.x + (paddle.width / 2) - (ball.width / 2);
            ball.y = paddle.y + paddle.height;
            if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) {
                ballSticky = false; 
                ballXSpeed = 200; 
                ballYSpeed = ballSpeedMagnitude;
            }
        } else {
            // Ball movement
            ball.x += ballXSpeed * delta; 
            ball.y += ballYSpeed * delta;
            
            // Wall collisions (Left/Right)
            if (ball.x < 0 || ball.x > Gdx.graphics.getWidth() - ball.width) ballXSpeed *= -1;
            
            // Ceiling collision (Accounting for HUD height)
            if (ball.y > Gdx.graphics.getHeight() - HUD_HEIGHT - ball.height) { 
                ballYSpeed *= -1; 
                ball.y = Gdx.graphics.getHeight() - HUD_HEIGHT - ball.height; 
            }
            
            // Bottom "Death" check - resets ball to sticky state
            if (ball.y < 0) ballSticky = true;

            // Paddle collision logic
            if (ball.overlaps(paddle)) { 
                ballYSpeed = Math.abs(ballYSpeed); // Ensure it always goes UP
                // Dynamic X-bounce: hitting the edge of the paddle sends the ball at a sharper angle
                ballXSpeed = ((ball.x + ball.width/2) - (paddle.x + paddle.width/2)) * 8f; 
                paddleSound.play();
            }

            // Brick collision logic
            for (int i = 0; i < bricks.size; i++) {
                if (ball.overlaps(bricks.get(i).rect)) {
                    ballYSpeed *= -1;
                    brickSound.play();
                    
                    Brick b = bricks.get(i);
                    // Spawn "juice" (particles) when a brick breaks
                    for(int p=0; p<12; p++) {
                        particles.add(new Particle(b.rect.x + b.rect.width/2, b.rect.y + b.rect.height/2, b.color));
                    }
                    bricks.removeIndex(i);
                    score += 100;
                    break; // Prevent multiple collisions in one frame
                }
            }
        }
        
        // Update and prune dead particles
        for (int i = 0; i < particles.size; i++) {
            particles.get(i).update(delta);
            if (particles.get(i).life <= 0) particles.removeIndex(i);
        }
    }

    private void drawGameWorld() {
        // 1. Draw UI Background and shapes
        Gdx.gl.glEnable(GL20.GL_BLEND); // Enable transparency for particles and overlays
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        
        // Draw HUD background
        shapeRenderer.setColor(0.05f, 0.05f, 0.1f, 0.8f);
        shapeRenderer.rect(0, Gdx.graphics.getHeight() - HUD_HEIGHT, Gdx.graphics.getWidth(), HUD_HEIGHT);
        shapeRenderer.setColor(Color.CYAN);
        shapeRenderer.rect(0, Gdx.graphics.getHeight() - HUD_HEIGHT, Gdx.graphics.getWidth(), 2);

        // Draw Bricks and Particles
        for (Brick brick : bricks) drawGlossyRect(brick.rect, brick.color);
        for (Particle p : particles) {
            shapeRenderer.setColor(p.color.r, p.color.g, p.color.b, p.life);
            shapeRenderer.rect(p.x, p.y, 3, 3);
        }
        shapeRenderer.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);

        // 2. Draw Sprites (Textures) and Text
        batch.begin();
        batch.draw(paddleTexture, paddle.x, paddle.y, paddle.width, paddle.height);
        batch.draw(ballTexture, ball.x, ball.y, ball.width, ball.height);
        font.setColor(Color.WHITE);
        font.draw(batch, "SCORE: " + score, 20, Gdx.graphics.getHeight() - 15);
        batch.end();
    }

    private void drawOverlay(String title, String subtitle) {
        // Darken the whole screen for menus
        Gdx.gl.glEnable(GL20.GL_BLEND);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0, 0, 0, 0.7f);
        shapeRenderer.rect(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        shapeRenderer.end();
        
        batch.begin();
        font.getData().setScale(2.5f);
        font.draw(batch, title, 0, Gdx.graphics.getHeight() / 2 + 100, Gdx.graphics.getWidth(), Align.center, false);
        
        font.getData().setScale(1.2f);
        font.draw(batch, subtitle, 0, Gdx.graphics.getHeight() / 2, Gdx.graphics.getWidth(), Align.center, false);
        batch.end();
    }

    // Custom shader-like effect using simple shape rectangles
    private void drawGlossyRect(Rectangle rect, Color color) {
        shapeRenderer.setColor(color);
        shapeRenderer.rect(rect.x, rect.y, rect.width, rect.height);
        // Highlight (Top half)
        shapeRenderer.setColor(1, 1, 1, 0.4f);
        shapeRenderer.rect(rect.x, rect.y + (rect.height * 0.5f), rect.width, rect.height * 0.5f);
        // Shadow (Bottom edge)
        shapeRenderer.setColor(0, 0, 0, 0.3f);
        shapeRenderer.rect(rect.x, rect.y, rect.width, 3);
    }

    @Override
    public void dispose() {
        // CRITICAL: LibGDX does not garbage collect native resources. Always dispose!
        shapeRenderer.dispose(); 
        batch.dispose(); 
        font.dispose();
        backgroundTexture.dispose(); 
        paddleTexture.dispose(); 
        ballTexture.dispose();
        menuMusic.dispose();
        gameMusic.dispose();
        paddleSound.dispose();
        brickSound.dispose();
    }
}