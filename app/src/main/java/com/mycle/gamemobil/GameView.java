package com.mycle.gamemobil;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Game Mobil "Cyber-Racer Edition" 
 * Developed by Mycle Andrianto
 */
public class GameView extends SurfaceView implements Runnable {

    private Thread thread;
    private volatile boolean isPlaying;
    private final int screenX, screenY;
    private final Paint paint;
    private final SurfaceHolder surfaceHolder;

    // Gameplay States
    private float score = 0;
    private int level = 1;
    private float gameSpeed = 1.8f;
    private float roadOffset = 0;
    private boolean isGameOver = false;
    
    // Road Curvature Logic (Making it "Cool")
    private float roadCurve = 0;
    private float targetRoadCurve = 0;
    private float curveTimer = 0;

    // Movement & Delta Time
    private long lastFrameTime;
    private float playerX = 0;
    private float targetPlayerX = 0;
    private final float lerpFactor = 12.0f;

    private final List<GameObject> objects = new ArrayList<>();
    private final List<Particle> particles = new ArrayList<>();
    private final Random random = new Random();
    private float spawnTimer = 0;

    // Shaders for "Cyberpunk" Style
    private Shader skyShader;
    private Shader gridShader;
    private Shader sunShader;
    private Shader bloomOverlay;

    public GameView(Context context, int screenX, int screenY) {
        super(context);
        this.screenX = screenX;
        this.screenY = screenY;
        this.surfaceHolder = getHolder();
        this.paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        
        initCyberAssets();
    }

    private void initCyberAssets() {
        // Neon Sky: Deep purple to black
        skyShader = new LinearGradient(0, 0, 0, screenY / 2f,
                Color.rgb(20, 0, 40), Color.rgb(5, 0, 10), Shader.TileMode.CLAMP);
        
        // Synthwave Grid Ground
        gridShader = new LinearGradient(0, screenY / 2f, 0, screenY,
                Color.rgb(40, 0, 60), Color.rgb(10, 0, 20), Shader.TileMode.CLAMP);
        
        // Retro Sun (Pink/Yellow Gradient)
        sunShader = new LinearGradient(screenX * 0.5f - 200, screenY * 0.1f, screenX * 0.5f + 200, screenY * 0.4f,
                Color.rgb(255, 0, 128), Color.rgb(255, 200, 0), Shader.TileMode.CLAMP);

        bloomOverlay = new RadialGradient(screenX / 2f, screenY / 2f, screenX * 1.2f,
                Color.TRANSPARENT, Color.argb(100, 0, 0, 0), Shader.TileMode.CLAMP);
    }

    private static class GameObject {
        float x, z;
        int type; // 0: Enemy, 1: Neon Pole
        int color;
        float speedMod;

        GameObject(float x, float z, int type, int color) {
            this.x = x;
            this.z = z;
            this.type = type;
            this.color = color;
            this.speedMod = 1.0f;
        }
    }

    private static class Particle {
        float x, y, vx, vy, life;
        int color;
        Particle(float x, float y, float vx, float vy, int color) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy; this.color = color; this.life = 1.0f;
        }
    }

    @Override
    public void run() {
        lastFrameTime = System.nanoTime();
        while (isPlaying) {
            long currentTime = System.nanoTime();
            float dt = (currentTime - lastFrameTime) / 1_000_000_000f;
            if (dt > 0.05f) dt = 0.05f;
            lastFrameTime = currentTime;

            if (!isGameOver) update(dt);
            draw();
        }
    }

    private void update(float dt) {
        float moveStep = gameSpeed * dt;
        roadOffset += moveStep;
        spawnTimer += moveStep;

        // Update Road Curve (Dynamic Curvature)
        curveTimer += dt;
        if (curveTimer > 3.0f) {
            targetRoadCurve = (random.nextFloat() * 2 - 1) * 0.8f;
            curveTimer = 0;
        }
        roadCurve += (targetRoadCurve - roadCurve) * dt * 0.5f;

        // Player Movement
        playerX += (targetPlayerX - playerX) * lerpFactor * dt;

        // Spawn logic
        if (spawnTimer > 0.35f) {
            // Neon Sidewalk Poles
            objects.add(new GameObject(-1.8f, 0, 1, Color.CYAN));
            objects.add(new GameObject(1.8f, 0, 1, Color.MAGENTA));
            
            // Traffic
            if (random.nextFloat() > 0.6f) {
                int[] neonColors = {Color.rgb(0, 255, 255), Color.rgb(255, 0, 255), Color.rgb(0, 255, 0)};
                objects.add(new GameObject(random.nextFloat() * 1.6f - 0.8f, 0, 0, neonColors[random.nextInt(neonColors.length)]));
            }
            spawnTimer = 0;
        }

        // Particle logic
        for (int i = 0; i < particles.size(); i++) {
            Particle p = particles.get(i);
            p.x += p.vx; p.y += p.vy; p.life -= 0.02f;
            if (p.life <= 0) particles.remove(i--);
        }

        for (int i = 0; i < objects.size(); i++) {
            GameObject obj = objects.get(i);
            obj.z += moveStep;

            // Collision
            if (obj.type == 0 && obj.z > 0.85f && obj.z < 0.98f) {
                if (Math.abs(obj.x - playerX) < 0.35f) {
                    isGameOver = true;
                    spawnExplosion(screenX/2f + playerX * screenX/2f, screenY * 0.9f);
                }
            }

            if (obj.z > 2.2f) {
                if (obj.type == 0 && !isGameOver) {
                    score++;
                    if ((int)score % 15 == 0) {
                        level++;
                        gameSpeed += 0.15f;
                    }
                }
                objects.remove(i--);
            }
        }
    }

    private void spawnExplosion(float x, float y) {
        for(int i=0; i<30; i++) {
            particles.add(new Particle(x, y, (random.nextFloat()-0.5f)*20, (random.nextFloat()-0.5f)*20, Color.YELLOW));
        }
    }

    private void draw() {
        if (!surfaceHolder.getSurface().isValid()) return;
        Canvas canvas = surfaceHolder.lockCanvas();
        if (canvas == null) return;

        // 1. Sky & Sun
        paint.setShader(skyShader);
        canvas.drawRect(0, 0, screenX, screenY / 2f, paint);
        
        paint.setShader(sunShader);
        canvas.drawCircle(screenX / 2f, screenY * 0.3f, 180, paint);
        // Sun stripes (Retro style)
        paint.setShader(null);
        paint.setColor(Color.rgb(5, 0, 10));
        for (int i = 0; i < 5; i++) {
            canvas.drawRect(screenX/2f - 200, screenY*0.25f + i*30, screenX/2f + 200, screenY*0.25f + i*30 + 10, paint);
        }

        // 2. Ground Grid
        paint.setShader(gridShader);
        canvas.drawRect(0, screenY / 2f, screenX, screenY, paint);
        paint.setShader(null);
        paint.setColor(Color.argb(50, 255, 0, 255));
        for (int i = 0; i < 10; i++) { // Horizontal lines
            float y = screenY/2f + (float)Math.pow(i/10f, 2) * (screenY/2f);
            canvas.drawLine(0, y, screenX, y, paint);
        }

        // 3. Road with Curve
        drawCyberRoad(canvas);

        // 4. Objects (Sorted depth)
        for (GameObject obj : objects) {
            drawCyberObject(canvas, obj);
        }

        // 5. Player
        drawPlayerCyber(canvas);

        // 6. Particles
        for (Particle p : particles) {
            paint.setColor(p.color);
            paint.setAlpha((int)(p.life * 255));
            canvas.drawCircle(p.x, p.y, 5, paint);
        }

        // 7. UI & Vignette
        paint.setShader(bloomOverlay);
        canvas.drawRect(0,0, screenX, screenY, paint);
        paint.setShader(null);
        
        drawCyberUI(canvas);

        surfaceHolder.unlockCanvasAndPost(canvas);
    }

    private void drawCyberRoad(Canvas canvas) {
        int horizon = screenY / 2;
        Path road = new Path();
        float xh = screenX * 0.46f;
        float xn = screenX * 1.5f;
        
        // Road drawing with "Pseudo-Curve"
        road.moveTo(screenX * 0.5f - 50 + (roadCurve * 50), horizon);
        road.lineTo(screenX * 0.5f + 50 + (roadCurve * 50), horizon);
        road.lineTo(screenX + xn, screenY);
        road.lineTo(-xn, screenY);
        road.close();
        
        paint.setColor(Color.BLACK);
        canvas.drawPath(road, paint);
        
        // Neon Borders
        paint.setStrokeWidth(10);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.CYAN);
        canvas.drawPath(road, paint);
        paint.setStyle(Paint.Style.FILL);

        // Neon Dashes
        paint.setColor(Color.argb(200, 255, 255, 255));
        for (float z = 0; z <= 1.0f; z += 0.2f) {
            float zPos = (z + (roadOffset % 0.2f));
            if (zPos > 1.0f) zPos -= 1.0f;
            float y = horizon + (zPos * zPos) * (screenY / 2f);
            float scale = 0.1f + zPos * 1.5f;
            float cx = screenX / 2f + (roadCurve * (1-zPos) * 100);
            canvas.drawRect(cx - 5 * scale, y, cx + 5 * scale, y + 30 * scale, paint);
        }
    }

    private void drawCyberObject(Canvas canvas, GameObject obj) {
        int horizon = screenY / 2;
        float zSq = obj.z * obj.z;
        float y = horizon + zSq * horizon;
        float scale = 0.05f + obj.z * 1.5f;
        float cx = screenX / 2f + (roadCurve * (1-obj.z) * 100);
        float x = cx + (obj.x * screenX / 2f * scale);

        if (obj.type == 1) { // Neon Pole
            paint.setColor(obj.color);
            paint.setShadowLayer(20 * scale, 0, 0, obj.color);
            canvas.drawRect(x - 5*scale, y - 200*scale, x + 5*scale, y, paint);
            paint.clearShadowLayer();
        } else { // Enemy Car
            drawCar(canvas, x, y, scale, obj.color, true);
        }
    }

    private void drawPlayerCyber(Canvas canvas) {
        float x = screenX / 2f + (playerX * screenX / 2f);
        drawCar(canvas, x, screenY * 0.9f, 1.8f, Color.WHITE, false);
    }

    private void drawCar(Canvas canvas, float x, float y, float scale, int color, boolean isOpponent) {
        float w = 100 * scale;
        float h = 150 * scale;

        // Shadow & Glow
        paint.setShadowLayer(25 * scale, 0, 0, isOpponent ? color : Color.CYAN);
        paint.setColor(color);
        
        // Body (Cyber Style - Sleek)
        RectF body = new RectF(x - w / 2, y - h * 0.8f, x + w / 2, y);
        canvas.drawRoundRect(body, 10 * scale, 10 * scale, paint);
        
        // Cockpit
        paint.setColor(Color.BLACK);
        RectF glass = new RectF(x - w / 3, y - h * 0.7f, x + w / 3, y - h * 0.4f);
        canvas.drawRoundRect(glass, 5 * scale, 5 * scale, paint);

        // Neon Underglow
        paint.setColor(isOpponent ? color : Color.CYAN);
        canvas.drawRect(x - w/2, y-2, x + w/2, y+2, paint);

        paint.clearShadowLayer();
    }

    private void drawCyberUI(Canvas canvas) {
        paint.setFakeBoldText(true);
        paint.setShadowLayer(15, 0, 0, Color.MAGENTA);
        paint.setColor(Color.WHITE);
        paint.setTextSize(70);
        canvas.drawText((int)score + " KM", 50, 100, paint);
        
        paint.setTextSize(30);
        paint.setColor(Color.CYAN);
        canvas.drawText("LEVEL: " + level, 50, 150, paint);

        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setColor(Color.WHITE);
        canvas.drawText("DEVELOPER: MYCLE ANDRIANTO", screenX - 50, 100, paint);
        paint.setTextAlign(Paint.Align.LEFT);

        if (isGameOver) {
            paint.setColor(Color.argb(200, 0,0,0));
            canvas.drawRect(0,0, screenX, screenY, paint);
            paint.setColor(Color.MAGENTA);
            paint.setTextSize(140);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("SYSTEM CRASH", screenX/2f, screenY/2f, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(50);
            canvas.drawText("TAP TO REBOOT", screenX/2f, screenY/2f + 100, paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
        paint.clearShadowLayer();
    }

    public void resume() {
        isPlaying = true;
        thread = new Thread(this);
        thread.start();
    }

    public void pause() {
        try {
            isPlaying = false;
            if (thread != null) thread.join();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (isGameOver) {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                performClick();
                restartGame();
            }
            return true;
        }
        targetPlayerX = (event.getX() / (screenX / 2f)) - 1.0f;
        if (targetPlayerX < -0.95f) targetPlayerX = -0.95f;
        if (targetPlayerX > 0.95f) targetPlayerX = 0.95f;
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void restartGame() {
        score = 0;
        level = 1;
        gameSpeed = 1.8f;
        isGameOver = false;
        objects.clear();
        particles.clear();
        playerX = 0;
        targetPlayerX = 0;
        roadCurve = 0;
    }
}
