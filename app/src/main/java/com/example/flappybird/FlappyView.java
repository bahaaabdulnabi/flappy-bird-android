package com.example.flappybird;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class FlappyView extends SurfaceView implements Runnable {

    private enum GameState {
        READY,
        PLAYING,
        PAUSED,
        GAME_OVER
    }

    private Thread gameThread;
    private volatile boolean isRunning = false;
    private final SurfaceHolder holder;
    private final SoundEffects soundEffects;
    private final Vibrator vibrator;
    private final SharedPreferences prefs;

    private GameState gameState = GameState.READY;

    // أبعاد الشاشة وعناصر البيئة
    private int width;
    private int height;
    private float groundHeight;
    private float groundScrollX = 0f;
    private float cityScrollX = 0f;

    // فيزياء الطائر وحركته
    private float birdX;
    private float birdY;
    private final float birdRadius = 40f;
    private float velocityY = 0f;
    private float birdRotation = 0f;
    private float wingAngle = 0f;
    private float animTimer = 0f;

    // الثوابت الفيزيائية (مضبوطة بالـ Delta Time)
    private static final float GRAVITY = 2850f;
    private static final float JUMP_VELOCITY = -920f;
    private static final float MAX_FALL_SPEED = 1350f;

    // كائنات اللعبة
    private static class Pipe {
        float x;
        float width;
        float topHeight;
        float gap;
        boolean passed;
        boolean isMoving;
        float moveDir;
        float moveSpeed;

        Pipe(float x, float width, float topHeight, float gap, boolean isMoving, float moveSpeed) {
            this.x = x;
            this.width = width;
            this.topHeight = topHeight;
            this.gap = gap;
            this.passed = false;
            this.isMoving = isMoving;
            this.moveDir = 1f;
            this.moveSpeed = moveSpeed;
        }
    }

    private static class Cloud {
        float x, y, scale, speed;

        Cloud(float x, float y, float scale, float speed) {
            this.x = x;
            this.y = y;
            this.scale = scale;
            this.speed = speed;
        }
    }

    private static class Particle {
        float x, y, vx, vy, alpha, size;
        int color;

        Particle(float x, float y, float vx, float vy, float size, int color) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.alpha = 255f;
            this.size = size;
            this.color = color;
        }
    }

    private static class FloatingPopup {
        String text;
        float x, y, alpha;

        FloatingPopup(String text, float x, float y) {
            this.text = text;
            this.x = x;
            this.y = y;
            this.alpha = 255f;
        }
    }

    private final List<Pipe> pipes = new ArrayList<>();
    private final List<Cloud> clouds = new ArrayList<>();
    private final List<Particle> particles = new ArrayList<>();
    private final List<FloatingPopup> popups = new ArrayList<>();
    private final Random random = new Random();

    private float basePipeSpeed = 420f;
    private float currentPipeSpeed = 420f;
    private float pipeWidth = 150f;
    private float pipeGap = 410f;
    private float pipeSpawnTimer = 0f;
    private float pipeSpawnInterval = 1.55f;

    // النتيجة والميداليات
    private int score = 0;
    private int highScore = 0;
    private boolean isNewHighScore = false;

    // تأثيرات الشاشة (اهتزاز + وميض)
    private float shakeTimer = 0f;
    private float flashAlpha = 0f;

    // أزرار الواجهة (HUD)
    private final RectF muteBtnRect = new RectF();
    private final RectF pauseBtnRect = new RectF();
    private final RectF restartBtnRect = new RectF();

    // أدوات الرسم (Paints & Shaders)
    private final Paint skyPaint = new Paint();
    private final Paint sunPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sunGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cloudPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cityPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint pipeBodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pipeBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint groundPaint = new Paint();
    private final Paint grassPaint = new Paint();
    private final Paint grassStripePaint = new Paint();
    private final Paint groundLinePaint = new Paint();

    private final Paint birdBodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint birdBellyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint birdWingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint birdOutlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint birdEyePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint birdPupilPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint birdBeakPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint particlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scoreTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scoreStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudBtnPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudIconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cardBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titleTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bodyTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint btnPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint medalPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint medalRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint flashPaint = new Paint();

    public FlappyView(Context context) {
        super(context);
        holder = getHolder();
        soundEffects = new SoundEffects();
        vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        prefs = context.getSharedPreferences("FlappyBirdProPrefs", Context.MODE_PRIVATE);
        highScore = prefs.getInt("HIGH_SCORE", 0);
        soundEffects.setMuted(prefs.getBoolean("IS_MUTED", false));

        initPaints();
    }

    private void initPaints() {
        sunPaint.setColor(Color.parseColor("#FFF59D"));
        sunGlowPaint.setColor(Color.parseColor("#33FFF59D"));

        cloudPaint.setColor(Color.parseColor("#F5FBFF"));
        cityPaint.setColor(Color.parseColor("#81D4FA"));
        hillPaint.setColor(Color.parseColor("#81C784"));

        pipeBorderPaint.setColor(Color.parseColor("#1B5E20"));
        pipeBorderPaint.setStyle(Paint.Style.STROKE);
        pipeBorderPaint.setStrokeWidth(5f);

        groundPaint.setColor(Color.parseColor("#DED895"));
        grassPaint.setColor(Color.parseColor("#73BF2E"));
        grassStripePaint.setColor(Color.parseColor("#9CE659"));
        groundLinePaint.setColor(Color.parseColor("#543847"));
        groundLinePaint.setStrokeWidth(6f);

        birdBodyPaint.setColor(Color.parseColor("#FFCA28"));
        birdBellyPaint.setColor(Color.parseColor("#FFF8E1"));
        birdWingPaint.setColor(Color.parseColor("#FFA000"));
        birdOutlinePaint.setColor(Color.parseColor("#3E2723"));
        birdOutlinePaint.setStyle(Paint.Style.STROKE);
        birdOutlinePaint.setStrokeWidth(4.5f);

        birdEyePaint.setColor(Color.WHITE);
        birdPupilPaint.setColor(Color.parseColor("#212121"));
        birdBeakPaint.setColor(Color.parseColor("#FF5722"));

        scoreTextPaint.setColor(Color.WHITE);
        scoreTextPaint.setTextSize(110f);
        scoreTextPaint.setFakeBoldText(true);
        scoreTextPaint.setTextAlign(Paint.Align.CENTER);

        scoreStrokePaint.setColor(Color.parseColor("#3E2723"));
        scoreStrokePaint.setTextSize(110f);
        scoreStrokePaint.setFakeBoldText(true);
        scoreStrokePaint.setTextAlign(Paint.Align.CENTER);
        scoreStrokePaint.setStyle(Paint.Style.STROKE);
        scoreStrokePaint.setStrokeWidth(12f);

        hudBtnPaint.setColor(Color.parseColor("#66000000"));
        hudIconPaint.setColor(Color.WHITE);
        hudIconPaint.setTextSize(38f);
        hudIconPaint.setFakeBoldText(true);
        hudIconPaint.setTextAlign(Paint.Align.CENTER);

        cardPaint.setColor(Color.parseColor("#F5EED2"));
        cardBorderPaint.setColor(Color.parseColor("#543847"));
        cardBorderPaint.setStyle(Paint.Style.STROKE);
        cardBorderPaint.setStrokeWidth(8f);

        titleTextPaint.setColor(Color.parseColor("#E65100"));
        titleTextPaint.setTextSize(74f);
        titleTextPaint.setFakeBoldText(true);
        titleTextPaint.setTextAlign(Paint.Align.CENTER);

        bodyTextPaint.setColor(Color.parseColor("#4E342E"));
        bodyTextPaint.setTextSize(46f);
        bodyTextPaint.setFakeBoldText(true);
        bodyTextPaint.setTextAlign(Paint.Align.CENTER);

        btnPaint.setColor(Color.parseColor("#43A047"));

        medalRingPaint.setStyle(Paint.Style.STROKE);
        medalRingPaint.setStrokeWidth(6f);
        medalRingPaint.setColor(Color.parseColor("#5D4037"));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        width = w;
        height = h;
        groundHeight = height * 0.14f;
        pipeGap = Math.max(360f, height * 0.21f);
        basePipeSpeed = width * 0.42f;

        // تدرج السماء الاحترافي
        skyPaint.setShader(new LinearGradient(
                0, 0, 0, height - groundHeight,
                Color.parseColor("#29B6F6"),
                Color.parseColor("#B3E5FC"),
                Shader.TileMode.CLAMP
        ));

        // إعداد السحب الأولية
        clouds.clear();
        clouds.add(new Cloud(width * 0.15f, height * 0.16f, 1.0f, 35f));
        clouds.add(new Cloud(width * 0.55f, height * 0.24f, 0.85f, 25f));
        clouds.add(new Cloud(width * 0.88f, height * 0.13f, 1.15f, 42f));

        // مواقع أزرار الـ HUD
        float btnSize = 95f;
        float topMargin = 55f;
        pauseBtnRect.set(width - btnSize - 35f, topMargin, width - 35f, topMargin + btnSize);
        muteBtnRect.set(width - (btnSize * 2) - 55f, topMargin, width - btnSize - 55f, topMargin + btnSize);

        resetGame();
    }

    private void resetGame() {
        birdX = width * 0.28f;
        birdY = height * 0.44f;
        velocityY = 0f;
        birdRotation = 0f;
        pipes.clear();
        particles.clear();
        popups.clear();

        score = 0;
        isNewHighScore = false;
        currentPipeSpeed = basePipeSpeed;
        pipeSpawnInterval = 1.55f;
        pipeSpawnTimer = 0f;
        shakeTimer = 0f;
        flashAlpha = 0f;
        gameState = GameState.READY;
    }

    @Override
    public void run() {
        long lastTime = System.nanoTime();
        while (isRunning) {
            long now = System.nanoTime();
            float dt = (now - lastTime) / 1_000_000_000f;
            lastTime = now;

            // حماية من القفزات الزمنية الكبيرة عند توقف التطبيق مؤقتاً
            if (dt > 0.05f) {
                dt = 0.05f;
            }

            update(dt);
            draw();

            try {
                Thread.sleep(10);
            } catch (InterruptedException ignored) {
            }
        }
    }

    private void update(float dt) {
        if (width == 0 || height == 0) return;

        animTimer += dt;

        if (shakeTimer > 0f) {
            shakeTimer -= dt;
        }
        if (flashAlpha > 0f) {
            flashAlpha = Math.max(0f, flashAlpha - 650f * dt);
        }

        // تحديث الجزيئات والنصوص العائمة في كل الحالات
        updateParticlesAndPopups(dt);

        if (gameState == GameState.PAUSED || gameState == GameState.GAME_OVER) {
            return;
        }

        // تحريك الخلفيات بنظام Parallax
        float scrollFactor = (gameState == GameState.READY) ? basePipeSpeed * 0.45f : currentPipeSpeed;
        groundScrollX = (groundScrollX + scrollFactor * dt) % 90f;
        cityScrollX = (cityScrollX + scrollFactor * 0.22f * dt) % 360f;

        for (Cloud cloud : clouds) {
            cloud.x -= cloud.speed * dt;
            if (cloud.x < -180f) {
                cloud.x = width + 180f;
                cloud.y = height * (0.10f + random.nextFloat() * 0.22f);
            }
        }

        if (gameState == GameState.READY) {
            birdY = (height * 0.44f) + (float) Math.sin(animTimer * 5.5f) * 16f;
            wingAngle = (float) Math.sin(animTimer * 12f) * 25f;
            birdRotation = 0f;
            return;
        }

        // --- حالة اللعب الفعلي (PLAYING) ---
        velocityY += GRAVITY * dt;
        if (velocityY > MAX_FALL_SPEED) {
            velocityY = MAX_FALL_SPEED;
        }
        birdY += velocityY * dt;

        // تدوير الطائر بسلاسة حسب السرعة العمودية
        if (velocityY < 0) {
            birdRotation = -26f;
            wingAngle = (float) Math.sin(animTimer * 28f) * 35f;
        } else {
            float fallRatio = Math.min(1f, velocityY / MAX_FALL_SPEED);
            birdRotation = -26f + (fallRatio * 106f); // يصل حتى +80 درجة عند السقوط
            wingAngle = 10f;
        }

        // سقف الشاشة
        if (birdY - birdRadius < 0) {
            birdY = birdRadius;
            velocityY = 0;
        }

        // الاصطدام بالأرض
        float playableBottom = height - groundHeight;
        if (birdY + birdRadius >= playableBottom) {
            birdY = playableBottom - birdRadius;
            triggerCrash();
            return;
        }

        // توليد الأعمدة مع تدرج الصعوبة
        pipeSpawnTimer += dt;
        if (pipeSpawnTimer >= pipeSpawnInterval) {
            pipeSpawnTimer = 0f;
            spawnPipe(playableBottom);
        }

        // مربع تصادم الطائر (أصغر قليلاً من الرسم ليكون عادلاً وممتعاً)
        RectF birdHitbox = new RectF(
                birdX - birdRadius * 0.72f,
                birdY - birdRadius * 0.72f,
                birdX + birdRadius * 0.72f,
                birdY + birdRadius * 0.72f
        );

        Iterator<Pipe> iterator = pipes.iterator();
        while (iterator.hasNext()) {
            Pipe pipe = iterator.next();
            pipe.x -= currentPipeSpeed * dt;

            // تحريك الأعمدة عمودياً في المستويات المتقدمة
            if (pipe.isMoving) {
                pipe.topHeight += pipe.moveDir * pipe.moveSpeed * dt;
                float minTop = height * 0.11f;
                float maxTop = playableBottom - pipe.gap - (height * 0.11f);
                if (pipe.topHeight <= minTop) {
                    pipe.topHeight = minTop;
                    pipe.moveDir = 1f;
                } else if (pipe.topHeight >= maxTop) {
                    pipe.topHeight = maxTop;
                    pipe.moveDir = -1f;
                }
            }

            RectF topPipeRect = new RectF(pipe.x, 0, pipe.x + pipe.width, pipe.topHeight);
            RectF bottomPipeRect = new RectF(pipe.x, pipe.topHeight + pipe.gap, pipe.x + pipe.width, playableBottom);

            if (RectF.intersects(birdHitbox, topPipeRect) || RectF.intersects(birdHitbox, bottomPipeRect)) {
                triggerCrash();
                return;
            }

            if (!pipe.passed && pipe.x + pipe.width < birdX - birdRadius * 0.5f) {
                pipe.passed = true;
                onScorePoint();
            }

            if (pipe.x + pipe.width < -60f) {
                iterator.remove();
            }
        }
    }

    private void spawnPipe(float playableBottom) {
        float dynamicGap = Math.max(310f, pipeGap - (score * 2.2f));
        float minTop = height * 0.11f;
        float maxTop = playableBottom - dynamicGap - (height * 0.11f);
        if (maxTop < minTop + 50f) {
            maxTop = minTop + 50f;
        }
        float topHeight = minTop + random.nextFloat() * (maxTop - minTop);

        // بدءاً من النقطة 8، تظهر أعمدة متحركة عمودياً لزيادة الإثارة
        boolean isMoving = score >= 8 && random.nextFloat() < 0.45f;
        float moveSpeed = 75f + Math.min(90f, score * 2f);

        pipes.add(new Pipe(width + 40f, pipeWidth, topHeight, dynamicGap, isMoving, moveSpeed));
    }

    private void onScorePoint() {
        score++;
        soundEffects.playScore();

        // زيادة السرعة تدريجياً
        currentPipeSpeed = basePipeSpeed + Math.min(260f, score * 7.5f);
        pipeSpawnInterval = Math.max(1.12f, 1.55f - (score * 0.012f));

        popups.add(new FloatingPopup("+1", birdX + 30f, birdY - 60f));
        spawnParticles(birdX, birdY, 10, Color.parseColor("#FFF176"));

        if (score > highScore) {
            highScore = score;
            isNewHighScore = true;
            prefs.edit().putInt("HIGH_SCORE", highScore).apply();
        }
    }

    private void triggerCrash() {
        if (gameState == GameState.GAME_OVER) return;
        gameState = GameState.GAME_OVER;
        shakeTimer = 0.35f;
        flashAlpha = 210f;
        soundEffects.playCrash();
        vibrateDevice();
        spawnParticles(birdX, birdY, 26, Color.parseColor("#FF7043"));
    }

    private void vibrateDevice() {
        if (vibrator != null && vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(140, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                vibrator.vibrate(140);
            }
        }
    }

    private void spawnParticles(float x, float y, int count, int color) {
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            float speed = 120f + random.nextFloat() * 340f;
            particles.add(new Particle(
                    x, y,
                    (float) Math.cos(angle) * speed,
                    (float) Math.sin(angle) * speed,
                    6f + random.nextFloat() * 8f,
                    color
            ));
        }
    }

    private void updateParticlesAndPopups(float dt) {
        Iterator<Particle> pIt = particles.iterator();
        while (pIt.hasNext()) {
            Particle p = pIt.next();
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.vy += 450f * dt;
            p.alpha -= 420f * dt;
            if (p.alpha <= 0f) {
                pIt.remove();
            }
        }

        Iterator<FloatingPopup> popIt = popups.iterator();
        while (popIt.hasNext()) {
            FloatingPopup pop = popIt.next();
            pop.y -= 110f * dt;
            pop.alpha -= 280f * dt;
            if (pop.alpha <= 0f) {
                popIt.remove();
            }
        }
    }

    private void draw() {
        if (!holder.getSurface().isValid()) return;
        Canvas canvas = holder.lockCanvas();
        if (canvas == null) return;

        try {
            canvas.save();

            // تطبيق اهتزاز الشاشة عند الاصطدام
            if (shakeTimer > 0f) {
                float mag = 22f * (shakeTimer / 0.35f);
                canvas.translate((random.nextFloat() - 0.5f) * mag, (random.nextFloat() - 0.5f) * mag);
            }

            float playableBottom = height - groundHeight;

            // 1. السماء والشمس
            canvas.drawRect(0, 0, width, playableBottom, skyPaint);
            canvas.drawCircle(width * 0.82f, height * 0.14f, 115f, sunGlowPaint);
            canvas.drawCircle(width * 0.82f, height * 0.14f, 70f, sunPaint);

            // 2. السحب
            for (Cloud c : clouds) {
                drawCloud(canvas, c);
            }

            // 3. أفق المدينة والتلال (Parallax)
            drawCityBackground(canvas, playableBottom);

            // 4. الأعمدة الاحترافية بتدرج لوني وإضاءة ثلاثية الأبعاد
            for (Pipe pipe : pipes) {
                drawPipe(canvas, pipe, playableBottom);
            }

            // 5. الأرضية والعشب المتحرك
            drawGround(canvas, playableBottom);

            // 6. الجزيئات والنصوص العائمة
            for (Particle p : particles) {
                particlePaint.setColor(p.color);
                particlePaint.setAlpha((int) Math.max(0, p.alpha));
                canvas.drawCircle(p.x, p.y, p.size, particlePaint);
            }

            for (FloatingPopup pop : popups) {
                bodyTextPaint.setColor(Color.WHITE);
                bodyTextPaint.setAlpha((int) Math.max(0, pop.alpha));
                bodyTextPaint.setTextSize(48f);
                canvas.drawText(pop.text, pop.x, pop.y, bodyTextPaint);
            }
            bodyTextPaint.setAlpha(255);

            // 7. رسم الطائر مع الدوران والجناح
            drawBird(canvas);

            // 8. واجهة المستخدم (النقاط وأزرار التحكم)
            drawHUD(canvas);

            // 9. البطاقات حسب حالة اللعبة
            if (gameState == GameState.READY) {
                drawReadyOverlay(canvas);
            } else if (gameState == GameState.PAUSED) {
                drawPausedOverlay(canvas);
            } else if (gameState == GameState.GAME_OVER) {
                drawGameOverCard(canvas);
            }

            // 10. وميض أبيض عند الاصطدام
            if (flashAlpha > 0f) {
                flashPaint.setColor(Color.argb((int) flashAlpha, 255, 255, 255));
                canvas.drawRect(0, 0, width, height, flashPaint);
            }

            canvas.restore();
        } finally {
            holder.unlockCanvasAndPost(canvas);
        }
    }

    private void drawCloud(Canvas canvas, Cloud c) {
        float r = 55f * c.scale;
        canvas.drawCircle(c.x, c.y, r, cloudPaint);
        canvas.drawCircle(c.x + r * 0.8f, c.y - r * 0.2f, r * 1.15f, cloudPaint);
        canvas.drawCircle(c.x + r * 1.7f, c.y + r * 0.05f, r * 0.9f, cloudPaint);
    }

    private void drawCityBackground(Canvas canvas, float playableBottom) {
        // مبانٍ بعيدة
        for (float x = -cityScrollX; x < width + 360f; x += 120f) {
            float bHeight = 130f + ((int) (x + cityScrollX) % 3) * 55f;
            canvas.drawRect(x, playableBottom - bHeight, x + 95f, playableBottom, cityPaint);
        }
        // تلال خضراء قريبة
        for (float x = -(cityScrollX * 1.5f) % 300f; x < width + 300f; x += 300f) {
            canvas.drawCircle(x + 150f, playableBottom + 30f, 175f, hillPaint);
        }
    }

    private void drawPipe(Canvas canvas, Pipe pipe, float playableBottom) {
        LinearGradient pipeShader = new LinearGradient(
                pipe.x, 0, pipe.x + pipe.width, 0,
                new int[]{
                        Color.parseColor("#2E7D32"),
                        Color.parseColor("#81C784"),
                        Color.parseColor("#43A047"),
                        Color.parseColor("#1B5E20")
                },
                new float[]{0f, 0.28f, 0.65f, 1f},
                Shader.TileMode.CLAMP
        );
        pipeBodyPaint.setShader(pipeShader);

        float capOverhang = 12f;
        float capHeight = 42f;

        // العمود العلوي
        canvas.drawRect(pipe.x, 0, pipe.x + pipe.width, pipe.topHeight, pipeBodyPaint);
        canvas.drawRect(pipe.x, 0, pipe.x + pipe.width, pipe.topHeight, pipeBorderPaint);

        RectF topCap = new RectF(pipe.x - capOverhang, pipe.topHeight - capHeight, pipe.x + pipe.width + capOverhang, pipe.topHeight);
        canvas.drawRoundRect(topCap, 8f, 8f, pipeBodyPaint);
        canvas.drawRoundRect(topCap, 8f, 8f, pipeBorderPaint);

        // العمود السفلي
        float bottomTop = pipe.topHeight + pipe.gap;
        canvas.drawRect(pipe.x, bottomTop, pipe.x + pipe.width, playableBottom, pipeBodyPaint);
        canvas.drawRect(pipe.x, bottomTop, pipe.x + pipe.width, playableBottom, pipeBorderPaint);

        RectF bottomCap = new RectF(pipe.x - capOverhang, bottomTop, pipe.x + pipe.width + capOverhang, bottomTop + capHeight);
        canvas.drawRoundRect(bottomCap, 8f, 8f, pipeBodyPaint);
        canvas.drawRoundRect(bottomCap, 8f, 8f, pipeBorderPaint);
    }

    private void drawGround(Canvas canvas, float playableBottom) {
        canvas.drawRect(0, playableBottom, width, height, groundPaint);

        float grassH = 34f;
        canvas.drawRect(0, playableBottom, width, playableBottom + grassH, grassPaint);

        // شرائط العشب المتحركة لإعطاء إحساس حقيقي بالسرعة
        for (float x = -groundScrollX; x < width + 90f; x += 90f) {
            Path stripe = new Path();
            stripe.moveTo(x, playableBottom);
            stripe.lineTo(x + 45f, playableBottom);
            stripe.lineTo(x + 25f, playableBottom + grassH);
            stripe.lineTo(x - 20f, playableBottom + grassH);
            stripe.close();
            canvas.drawPath(stripe, grassStripePaint);
        }

        canvas.drawLine(0, playableBottom, width, playableBottom, groundLinePaint);
        canvas.drawLine(0, playableBottom + grassH, width, playableBottom + grassH, groundLinePaint);
    }

    private void drawBird(Canvas canvas) {
        canvas.save();
        canvas.translate(birdX, birdY);
        canvas.rotate(birdRotation);

        // الجسم البيضاوي
        RectF bodyRect = new RectF(-birdRadius * 1.12f, -birdRadius * 0.92f, birdRadius * 1.12f, birdRadius * 0.92f);
        canvas.drawOval(bodyRect, birdBodyPaint);

        // البطن الفاتح
        RectF bellyRect = new RectF(-birdRadius * 0.7f, 0f, birdRadius * 0.85f, birdRadius * 0.85f);
        canvas.drawOval(bellyRect, birdBellyPaint);
        canvas.drawOval(bodyRect, birdOutlinePaint);

        // العين
        canvas.drawCircle(birdRadius * 0.42f, -birdRadius * 0.25f, 14f, birdEyePaint);
        canvas.drawCircle(birdRadius * 0.42f, -birdRadius * 0.25f, 14f, birdOutlinePaint);
        canvas.drawCircle(birdRadius * 0.52f, -birdRadius * 0.25f, 6.5f, birdPupilPaint);

        // المنقار (علوي وسفلي)
        Path topBeak = new Path();
        topBeak.moveTo(birdRadius * 0.85f, -6f);
        topBeak.lineTo(birdRadius * 1.45f, 4f);
        topBeak.lineTo(birdRadius * 0.85f, 8f);
        topBeak.close();
        canvas.drawPath(topBeak, birdBeakPaint);
        canvas.drawPath(topBeak, birdOutlinePaint);

        Path bottomBeak = new Path();
        bottomBeak.moveTo(birdRadius * 0.85f, 8f);
        bottomBeak.lineTo(birdRadius * 1.32f, 12f);
        bottomBeak.lineTo(birdRadius * 0.85f, 19f);
        bottomBeak.close();
        canvas.drawPath(bottomBeak, birdBeakPaint);
        canvas.drawPath(bottomBeak, birdOutlinePaint);

        // الجناح المتحرك
        canvas.save();
        canvas.translate(-birdRadius * 0.2f, 4f);
        canvas.rotate(wingAngle);
        RectF wingRect = new RectF(-24f, -12f, 16f, 16f);
        canvas.drawOval(wingRect, birdWingPaint);
        canvas.drawOval(wingRect, birdOutlinePaint);
        canvas.restore();

        canvas.restore();
    }

    private void drawHUD(Canvas canvas) {
        // النتيجة في الأعلى أثناء اللعب
        if (gameState == GameState.PLAYING || gameState == GameState.PAUSED) {
            String scoreStr = String.valueOf(score);
            canvas.drawText(scoreStr, width / 2f, 160f, scoreStrokePaint);
            canvas.drawText(scoreStr, width / 2f, 160f, scoreTextPaint);
        }

        // زر الصوت
        canvas.drawRoundRect(muteBtnRect, 24f, 24f, hudBtnPaint);
        String soundLabel = soundEffects.isMuted() ? "🔇" : "🔊";
        canvas.drawText(soundLabel, muteBtnRect.centerX(), muteBtnRect.centerY() + 14f, hudIconPaint);

        // زر الإيقاف المؤقت
        if (gameState == GameState.PLAYING || gameState == GameState.PAUSED) {
            canvas.drawRoundRect(pauseBtnRect, 24f, 24f, hudBtnPaint);
            String pauseLabel = (gameState == GameState.PAUSED) ? "▶" : "❚❚";
            canvas.drawText(pauseLabel, pauseBtnRect.centerX(), pauseBtnRect.centerY() + 14f, hudIconPaint);
        }
    }

    private void drawReadyOverlay(Canvas canvas) {
        titleTextPaint.setColor(Color.WHITE);
        titleTextPaint.setShadowLayer(10f, 0f, 6f, Color.parseColor("#88000000"));
        titleTextPaint.setTextSize(88f);
        canvas.drawText("FLAPPY BIRD", width / 2f, height * 0.25f, titleTextPaint);
        titleTextPaint.clearShadowLayer();

        bodyTextPaint.setColor(Color.WHITE);
        bodyTextPaint.setTextSize(46f);
        canvas.drawText("أعلى نتيجة: " + highScore, width / 2f, height * 0.32f, bodyTextPaint);

        float pulse = 1.0f + (float) Math.sin(animTimer * 6f) * 0.06f;
        canvas.save();
        canvas.scale(pulse, pulse, width / 2f, height * 0.62f);
        canvas.drawText("اضغط على الشاشة للانطلاق!", width / 2f, height * 0.62f, bodyTextPaint);
        canvas.restore();
    }

    private void drawPausedOverlay(Canvas canvas) {
        canvas.drawColor(Color.parseColor("#88000000"));
        titleTextPaint.setColor(Color.WHITE);
        titleTextPaint.setTextSize(82f);
        canvas.drawText("اللعبة متوقفة", width / 2f, height * 0.45f, titleTextPaint);

        bodyTextPaint.setColor(Color.WHITE);
        bodyTextPaint.setTextSize(44f);
        canvas.drawText("اضغط في أي مكان للمتابعة", width / 2f, height * 0.53f, bodyTextPaint);
    }

    private void drawGameOverCard(Canvas canvas) {
        canvas.drawColor(Color.parseColor("#77000000"));

        float cardW = width * 0.82f;
        float cardH = height * 0.44f;
        float left = (width - cardW) / 2f;
        float top = height * 0.25f;
        RectF cardRect = new RectF(left, top, left + cardW, top + cardH);

        canvas.drawRoundRect(cardRect, 36f, 36f, cardPaint);
        canvas.drawRoundRect(cardRect, 36f, 36f, cardBorderPaint);

        titleTextPaint.setColor(Color.parseColor("#D84315"));
        titleTextPaint.setTextSize(68f);
        canvas.drawText("انتهت اللعبة!", width / 2f, top + 95f, titleTextPaint);

        // عرض الميدالية حسب النتيجة
        float medalX = left + cardW * 0.25f;
        float medalY = top + cardH * 0.50f;
        drawMedal(canvas, medalX, medalY);

        // عرض النتيجة والأفضل
        float statsX = left + cardW * 0.68f;
        bodyTextPaint.setColor(Color.parseColor("#5D4037"));
        bodyTextPaint.setTextSize(38f);
        canvas.drawText("النتيجة", statsX, top + cardH * 0.38f, bodyTextPaint);
        bodyTextPaint.setTextSize(64f);
        canvas.drawText(String.valueOf(score), statsX, top + cardH * 0.49f, bodyTextPaint);

        bodyTextPaint.setTextSize(38f);
        String bestLabel = isNewHighScore ? "رقم قياسي جديد!" : "أفضل نتيجة";
        bodyTextPaint.setColor(isNewHighScore ? Color.parseColor("#D32F2F") : Color.parseColor("#5D4037"));
        canvas.drawText(bestLabel, statsX, top + cardH * 0.64f, bodyTextPaint);

        bodyTextPaint.setColor(Color.parseColor("#5D4037"));
        bodyTextPaint.setTextSize(64f);
        canvas.drawText(String.valueOf(highScore), statsX, top + cardH * 0.75f, bodyTextPaint);

        // زر إعادة اللعب
        float btnW = cardW * 0.72f;
        float btnH = 115f;
        restartBtnRect.set((width - btnW) / 2f, top + cardH + 45f, (width + btnW) / 2f, top + cardH + 45f + btnH);

        canvas.drawRoundRect(restartBtnRect, 30f, 30f, btnPaint);
        canvas.drawRoundRect(restartBtnRect, 30f, 30f, cardBorderPaint);

        bodyTextPaint.setColor(Color.WHITE);
        bodyTextPaint.setTextSize(48f);
        canvas.drawText("العب مرة أخرى", restartBtnRect.centerX(), restartBtnRect.centerY() + 16f, bodyTextPaint);
    }

    private void drawMedal(Canvas canvas, float cx, float cy) {
        String tierName;
        if (score >= 30) {
            medalPaint.setColor(Color.parseColor("#E0F7FA")); // بلاتيني
            tierName = "بلاتينية";
        } else if (score >= 15) {
            medalPaint.setColor(Color.parseColor("#FFD54F")); // ذهبي
            tierName = "ذهبية";
        } else if (score >= 8) {
            medalPaint.setColor(Color.parseColor("#CFD8DC")); // فضي
            tierName = "فضية";
        } else if (score >= 3) {
            medalPaint.setColor(Color.parseColor("#D7A86E")); // برونزي
            tierName = "برونزية";
        } else {
            medalPaint.setColor(Color.parseColor("#D7CCC8")); // بدون ميدالية
            tierName = "بدون";
        }

        canvas.drawCircle(cx, cy, 62f, medalPaint);
        canvas.drawCircle(cx, cy, 62f, medalRingPaint);

        bodyTextPaint.setColor(Color.parseColor("#4E342E"));
        bodyTextPaint.setTextSize(30f);
        canvas.drawText("ميدالية", cx, cy - 6f, bodyTextPaint);
        canvas.drawText(tierName, cx, cy + 28f, bodyTextPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            float tx = event.getX();
            float ty = event.getY();

            // 1. التحقق من زر كتم الصوت
            if (muteBtnRect.contains(tx, ty)) {
                boolean newMute = !soundEffects.isMuted();
                soundEffects.setMuted(newMute);
                prefs.edit().putBoolean("IS_MUTED", newMute).apply();
                return true;
            }

            // 2. التحقق من زر الإيقاف المؤقت
            if ((gameState == GameState.PLAYING || gameState == GameState.PAUSED) && pauseBtnRect.contains(tx, ty)) {
                gameState = (gameState == GameState.PLAYING) ? GameState.PAUSED : GameState.PLAYING;
                return true;
            }

            // 3. التعامل مع حالة اللعبة الحالية
            switch (gameState) {
                case READY:
                    gameState = GameState.PLAYING;
                    performJump();
                    break;
                case PLAYING:
                    performJump();
                    break;
                case PAUSED:
                    gameState = GameState.PLAYING;
                    break;
                case GAME_OVER:
                    if (restartBtnRect.contains(tx, ty)) {
                        resetGame();
                    }
                    break;
            }
            return true;
        }
        return super.onTouchEvent(event);
    }

    private void performJump() {
        velocityY = JUMP_VELOCITY;
        soundEffects.playJump();
        spawnParticles(birdX - birdRadius * 0.8f, birdY + 10f, 6, Color.WHITE);
    }

    public void resume() {
        isRunning = true;
        gameThread = new Thread(this);
        gameThread.start();
    }

    public void pause() {
        isRunning = false;
        if (gameState == GameState.PLAYING) {
            gameState = GameState.PAUSED;
        }
        if (gameThread != null) {
            try {
                gameThread.join();
            } catch (InterruptedException ignored) {
            }
        }
    }
}
