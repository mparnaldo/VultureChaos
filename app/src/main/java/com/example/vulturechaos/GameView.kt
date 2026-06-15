package com.example.vulturechaos

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * GameView: O Caos em estado puro e de alta qualidade visual.
 * 10 Níveis, 10 Chefões temáticos e 5 tipos de inimigos gordinhos.
 */
class GameView(context: Context) : SurfaceView(context), SurfaceHolder.Callback, Runnable {

    private enum class GameState {
        START, CHARACTER_SELECTION, MODE_SELECTION, PLAYING, GAME_OVER
    }

    private enum class GameMode {
        FLAPPY, CHAOS
    }

    private enum class CharacterType(val displayName: String, val description: String) {
        BASICO("Urubu Comum", "O clássico carniceiro dos céus."),
        MORCEGO("Urubu Batman", "Justiça com asas de morcego e bat-vômito."),
        DEADPOOL("Urubu Deadpool", "Zuêra sem limites, katanas e tiros rápidos."),
        SPIDERMAN("Urubu Spidey", "Lança teias pegajosas e faz acrobacias."),
        IRONMAN("Urubu de Ferro", "Gênio, bilionário, filantropo e laser repulsor."),
        SHREK("Urubu Shrek", "O ogro do pântano alado que arrota fogo/lama."),
        HULK("Urubu Hulk", "Musculoso, esmagador e com bafo gama."),
        SUPERMAN("Super Urubu", "O Homem de Aço com visão de calor térmica.")
    }

    private enum class EnemyType {
        BASIC, KAMIKAZE, SHIELD, BOMBER, GHOST
    }

    private var gameState = GameState.START
    private var selectedMode = GameMode.FLAPPY
    private var selectedCharacter = CharacterType.BASICO
    
    private var gameThread: Thread? = null
    private var isPlaying = false
    private val surfaceHolder: SurfaceHolder = holder
    private var canvas: Canvas? = null

    private val birdPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val enemyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val enemyShotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF9800") }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 100f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    
    private val uiPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pipePaint = Paint().apply { style = Paint.Style.FILL }

    private var screenWidth = 0
    private var screenHeight = 0

    private var birdX = 0f
    private var birdY = 0f
    private var birdVelocity = 0f
    private val birdSize = 220f
    private val gravity = 1.3f
    private val jumpStrength = -26f
    
    private var playerHitFrames = 0
    private var playerAttackFrames = 0
    private var isDying = false
    private var deathAngle = 0f

    private var targetX = 0f
    private var targetY = 0f

    private var currentFrame = 0
    private val totalFrames = 6 
    private var frameTicker = 0
    private val frameDelay = 4

    private var currentLevel = 1
    private var levelProgress = 0
    private var backgroundScroll = 0f
    
    private val environmentalParticles = mutableListOf<EnvParticle>()

    private val pipes = mutableListOf<Pipe>()
    private val enemies = mutableListOf<Enemy>()
    private val playerShots = mutableListOf<Projectile>()
    private val enemyShots = mutableListOf<Projectile>()
    private val particles = mutableListOf<Particle>()
    
    private var activeBoss: Boss? = null

    private val pipeWidth = 260f
    private val pipeGap = 460f
    private var pipeSpeed = 16f
    private var score = 0
    private var playerHealth = 100

    private var lastShotTime = 0L
    private var lastEnemyTime = 0L

    private var splashBitmap: Bitmap? = null
    private var bgLvl1: Bitmap? = null
    private var bgLvl2: Bitmap? = null
    private var bgLvl3: Bitmap? = null
    private var bgLvl4: Bitmap? = null
    private var bgLvl9: Bitmap? = null
    private var enemyRawBitmap: Bitmap? = null
    private var bossRawBitmap: Bitmap? = null
    private var enemyBitmap: Bitmap? = null
    private var bossBitmap: Bitmap? = null

    private val characterBitmaps = mutableMapOf<CharacterType, Bitmap>()
    private val characterFlyBitmaps = mutableMapOf<CharacterType, Bitmap>()

    init {
        surfaceHolder.addCallback(this)
        loadBitmaps()
    }

    private fun loadBitmaps() {
        try {
            splashBitmap = loadResBitmap("tela_inicial")
            bgLvl1 = loadResBitmap("bg_flappy_lvl1")
            bgLvl2 = loadResBitmap("bg_flappy_lvl2")
            bgLvl3 = loadResBitmap("bg_flappy_lvl3")
            bgLvl4 = loadResBitmap("bg_flappy_lvl4")
            bgLvl9 = loadResBitmap("bg_flappy_lvl9")
            
            enemyRawBitmap = loadResBitmap("enemy_basic")
            bossRawBitmap = loadResBitmap("boss_lvl2")
            
            enemyRawBitmap?.let { enemyBitmap = removeCheckers(it) }
            bossRawBitmap?.let { bossBitmap = removeCheckers(it) }

            loadCharacterSkin(CharacterType.BASICO, "vulture_basico", "vulture_basico_fly")
            loadCharacterSkin(CharacterType.MORCEGO, "vulture_morcego", "vulture_morcego_fly")
            loadCharacterSkin(CharacterType.DEADPOOL, "vulture_deadpool", null)
            loadCharacterSkin(CharacterType.SPIDERMAN, "vulture_spiderman", null)
            loadCharacterSkin(CharacterType.IRONMAN, "vulture_ironman", null)
            loadCharacterSkin(CharacterType.SHREK, "vulture_shrek", null)
            loadCharacterSkin(CharacterType.HULK, "vulture_hulk", null)
            loadCharacterSkin(CharacterType.SUPERMAN, "vulture_superman", null)
        } catch (e: Exception) {}
    }

    private fun loadCharacterSkin(type: CharacterType, staticRes: String, flyRes: String?) {
        val staticBmp = loadResBitmap(staticRes)
        staticBmp?.let { characterBitmaps[type] = removeCheckers(it) }
        
        if (flyRes != null) {
            val flyBmp = loadResBitmap(flyRes)
            flyBmp?.let { characterFlyBitmaps[type] = it }
        }
    }

    private fun loadResBitmap(resName: String): Bitmap? {
        val id = resources.getIdentifier(resName, "drawable", context.packageName)
        return if (id != 0) BitmapFactory.decodeResource(resources, id) else null
    }

    private fun removeCheckers(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val color = pixels[i]
            val r = Color.red(color)
            val g = Color.green(color)
            val b = Color.blue(color)
            val a = Color.alpha(color)
            
            val isWhite = r > 235 && g > 235 && b > 235
            val isGray = r in 180..218 && g in 180..218 && b in 180..218 && abs(r - g) < 8 && abs(g - b) < 8
            val isGreen = g > 140 && r < 120 && b < 120

            if ((isWhite || isGray || isGreen) && a > 0) {
                pixels[i] = Color.TRANSPARENT
            }
        }
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        screenWidth = width
        screenHeight = height
        gameState = GameState.START
        isPlaying = true
        gameThread = Thread(this)
        gameThread?.start()
    }

    override fun surfaceChanged(holder: SurfaceHolder, f: Int, w: Int, h: Int) {
        screenWidth = w; screenHeight = h
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        isPlaying = false
        try { gameThread?.join() } catch (e: InterruptedException) {}
    }

    private fun resetGame() {
        birdX = screenWidth / 4f
        birdY = screenHeight / 2f
        targetX = birdX; targetY = birdY
        birdVelocity = 0f
        score = 0
        currentLevel = 1
        levelProgress = 0
        playerHealth = 100
        isDying = false
        deathAngle = 0f
        playerHitFrames = 0; playerAttackFrames = 0
        pipeSpeed = 16f
        pipes.clear(); enemies.clear(); playerShots.clear(); enemyShots.clear(); particles.clear()
        environmentalParticles.clear()
        activeBoss = null
        if (selectedMode == GameMode.FLAPPY) spawnPipe()
    }

    private fun spawnPipe() {
        val minH = 150f
        val maxH = screenHeight - pipeGap - minH
        pipes.add(Pipe(screenWidth.toFloat(), (minH.toInt()..maxH.toInt()).random().toFloat()))
    }

    private fun spawnEnemy() {
        if (activeBoss != null) return
        val y = (150..(screenHeight - 200)).random().toFloat()
        val allowedTypes = mutableListOf(EnemyType.BASIC)
        if (currentLevel >= 2) allowedTypes.add(EnemyType.KAMIKAZE)
        if (currentLevel >= 3) allowedTypes.add(EnemyType.SHIELD)
        if (currentLevel >= 4) {
            allowedTypes.add(EnemyType.BOMBER)
            allowedTypes.add(EnemyType.GHOST)
        }
        val chosenType = allowedTypes.random()
        val hp = when (chosenType) {
            EnemyType.SHIELD -> 3
            EnemyType.BOMBER -> 4
            else -> 1
        }
        enemies.add(Enemy(screenWidth.toFloat(), y, chosenType, hp, y))
    }

    override fun run() {
        while (isPlaying) {
            update()
            draw()
            try { Thread.sleep(16) } catch (e: Exception) {}
        }
    }

    private fun update() {
        backgroundScroll -= 2f
        if (backgroundScroll <= -screenWidth) backgroundScroll = 0f

        frameTicker++
        if (frameTicker >= frameDelay) { frameTicker = 0; currentFrame = (currentFrame + 1) % totalFrames }
        if (playerHitFrames > 0) playerHitFrames--
        if (playerAttackFrames > 0) playerAttackFrames--

        val pit = particles.iterator()
        while (pit.hasNext()) {
            val p = pit.next()
            p.update()
            if (p.life <= 0) pit.remove()
        }
        updateEnvironmentalEffects()

        if (gameState != GameState.PLAYING) return

        if (isDying) {
            deathAngle += 15f
            birdY += 20f
            if (birdY > screenHeight) gameState = GameState.GAME_OVER
            return
        }

        if (selectedMode == GameMode.FLAPPY) updateFlappy() else updateChaos()
    }

    private fun updateEnvironmentalEffects() {
        if (gameState == GameState.PLAYING) {
            when (currentLevel) {
                4 -> {
                    if (Math.random() < 0.15) environmentalParticles.add(EnvParticle(
                        (0..screenWidth).random().toFloat(), screenHeight.toFloat(), 
                        0f, -(1f + Math.random().toFloat() * 4f), Color.argb(120, 200, 230, 255), (6..18).random().toFloat()
                    ))
                }
                5 -> {
                    if (Math.random() < 0.25) environmentalParticles.add(EnvParticle(
                        (0..screenWidth).random().toFloat(), 0f, 
                        (Math.random().toFloat() * 2f - 1f), (2f + Math.random().toFloat() * 5f), Color.WHITE, (4..12).random().toFloat()
                    ))
                }
                7 -> {
                    if (Math.random() < 0.1) environmentalParticles.add(EnvParticle(
                        screenWidth.toFloat(), screenHeight - (10..150).random().toFloat(),
                        -(1f + Math.random().toFloat() * 3f), 0f, Color.argb(80, 100, 80, 120), (30..70).random().toFloat()
                    ))
                }
                8 -> {
                    if (Math.random() < 0.2) environmentalParticles.add(EnvParticle(
                        (0..screenWidth).random().toFloat(), screenHeight.toFloat() - 40f,
                        (Math.random().toFloat() * 2f - 1f), -(2f + Math.random().toFloat() * 6f), Color.parseColor("#FF6D00"), (5..12).random().toFloat()
                    ))
                }
            }
        }
        val it = environmentalParticles.iterator()
        while (it.hasNext()) {
            val ep = it.next()
            ep.x += ep.vx; ep.y += ep.vy
            if (ep.y < 0 || ep.y > screenHeight || ep.x < 0 || ep.x > screenWidth) it.remove()
        }
    }

    private fun triggerDeath() {
        isDying = true
        spawnParticles(birdX + birdSize/2, birdY + birdSize/2, Color.BLACK, 50)
        spawnParticles(birdX + birdSize/2, birdY + birdSize/2, Color.RED, 25)
    }

    private fun updateFlappy() {
        birdVelocity += gravity
        birdY += birdVelocity
        if (birdY < 0) birdY = 0f
        if (birdY > screenHeight - birdSize) triggerDeath()
        pipeSpeed = 16f + (currentLevel - 1) * 2.5f

        val it = pipes.iterator()
        val birdRect = RectF(birdX + 50, birdY + 50, birdX + birdSize - 50, birdY + birdSize - 50)
        while (it.hasNext()) {
            val p = it.next()
            p.x -= pipeSpeed
            if (RectF.intersects(birdRect, RectF(p.x, 0f, p.x + pipeWidth, p.topHeight)) ||
                RectF.intersects(birdRect, RectF(p.x, p.topHeight + pipeGap, p.x + pipeWidth, screenHeight.toFloat()))) triggerDeath()
            if (!p.passed && birdX > p.x + pipeWidth) {
                score++
                levelProgress++
                if (levelProgress >= 5) {
                    levelProgress = 0
                    if (currentLevel < 10) {
                        currentLevel++
                        spawnParticles(birdX, birdY, Color.CYAN, 40)
                    }
                }
                p.passed = true
            }
            if (p.x + pipeWidth < 0) it.remove()
        }
        if (pipes.isEmpty() || pipes.last().x < screenWidth - 750) spawnPipe()
    }

    private fun updateChaos() {
        birdX += (targetX - birdX) * 0.12f
        birdY += (targetY - birdY) * 0.12f
        birdX = birdX.coerceIn(0f, screenWidth - birdSize)
        birdY = birdY.coerceIn(0f, screenHeight - birdSize)

        val now = System.currentTimeMillis()
        val shotCooldown = when (selectedCharacter) {
            CharacterType.DEADPOOL -> 170L
            CharacterType.HULK -> 650L
            CharacterType.IRONMAN -> 270L
            else -> 350L
        }

        if (now - lastShotTime > shotCooldown) {
            playerShots.add(Projectile(birdX + birdSize, birdY + birdSize/2 - 10, 27f, true, selectedCharacter))
            playerAttackFrames = 5
            lastShotTime = now
        }

        val levelFromScore = (score / 100) + 1
        val targetLvl = levelFromScore.coerceAtMost(10)
        
        if (targetLvl > currentLevel && activeBoss == null) {
            currentLevel = targetLvl
            activeBoss = Boss(screenWidth.toFloat(), screenHeight / 3f, currentLevel)
            spawnParticles(screenWidth / 2f, screenHeight / 2f, Color.RED, 60)
        }

        if (activeBoss == null) {
            val spawnRate = (1600 - (currentLevel - 1) * 120).coerceAtLeast(600)
            if (now - lastEnemyTime > spawnRate) {
                spawnEnemy()
                lastEnemyTime = now
            }
        }

        val sit = playerShots.iterator()
        while (sit.hasNext()) {
            val s = sit.next()
            s.x += s.speed
            if (s.charType == CharacterType.SPIDERMAN) s.y += sin(s.x / 40f) * 4f
            if (s.x > screenWidth) sit.remove()
        }

        val eit = enemies.iterator()
        val birdRect = RectF(birdX + 40, birdY + 40, birdX + birdSize - 40, birdY + birdSize - 40)
        while (eit.hasNext()) {
            val e = eit.next()
            val sizeEnemy = if (e.type == EnemyType.SHIELD) 180f else if (e.type == EnemyType.BOMBER) 200f else 140f
            when (e.type) {
                EnemyType.BASIC -> {
                    e.x -= (10f + currentLevel * 1.5f)
                    if (Math.random() < 0.015) enemyShots.add(Projectile(e.x, e.y + sizeEnemy/2, -16f, false, CharacterType.BASICO))
                }
                EnemyType.KAMIKAZE -> {
                    e.x -= (16f + currentLevel * 2f)
                    e.y += (birdY + birdSize/2 - (e.y + sizeEnemy/2)) * 0.08f
                }
                EnemyType.SHIELD -> e.x -= (6f + currentLevel * 0.8f)
                EnemyType.BOMBER -> {
                    e.x -= (8f + currentLevel * 1f)
                    if (Math.random() < 0.02) {
                        val bomb = Projectile(e.x + sizeEnemy/2, e.y + sizeEnemy, 0f, false, CharacterType.BASICO)
                        bomb.isBomb = true
                        enemyShots.add(bomb)
                    }
                }
                EnemyType.GHOST -> {
                    e.x -= (9f + currentLevel * 1.2f)
                    e.y = e.startY + sin(e.x / 60f) * 110f
                    if (Math.random() < 0.012) {
                        val proj = Projectile(e.x, e.y + sizeEnemy/2, -14f, false, CharacterType.BASICO)
                        proj.isGhostShot = true
                        enemyShots.add(proj)
                    }
                }
            }
            val eRect = RectF(e.x, e.y, e.x + sizeEnemy, e.y + sizeEnemy)
            if (RectF.intersects(birdRect, eRect)) {
                val dmg = if (e.type == EnemyType.SHIELD) 25 else if (e.type == EnemyType.BOMBER) 30 else 15
                playerHealth -= dmg
                playerHitFrames = 10
                spawnParticles(birdX + birdSize/2, birdY + birdSize/2, Color.RED, 15)
                eit.remove()
                if (playerHealth <= 0) triggerDeath()
                continue
            }
            val psit = playerShots.iterator()
            while (psit.hasNext()) {
                val ps = psit.next()
                if (eRect.contains(ps.x, ps.y)) {
                    if (e.type == EnemyType.SHIELD && ps.x < e.x + 50f && ps.charType != CharacterType.HULK) {
                        spawnParticles(ps.x, ps.y, Color.YELLOW, 10)
                        psit.remove()
                        break
                    }
                    val damage = if (ps.charType == CharacterType.HULK) 3 else 1
                    e.hp -= damage
                    spawnParticles(ps.x, ps.y, getParticleColor(ps.charType), 12)
                    psit.remove()
                    if (e.hp <= 0) {
                        score += if (e.type == EnemyType.BOMBER) 25 else if (e.type == EnemyType.SHIELD) 20 else 10
                        val deathColor = if (e.type == EnemyType.KAMIKAZE) Color.RED else if (e.type == EnemyType.GHOST) Color.argb(120, 200, 200, 255) else if (e.type == EnemyType.SHIELD) Color.YELLOW else Color.parseColor("#9C27B0")
                        spawnParticles(e.x + sizeEnemy/2, e.y + sizeEnemy/2, deathColor, 25)
                        eit.remove()
                    }
                    break
                }
            }
            if (e.x + sizeEnemy < 0) eit.remove()
        }

        activeBoss?.let { boss ->
            boss.update(screenWidth, screenHeight, birdY)
            executeBossAttackPattern(boss)
            val bossRect = RectF(boss.x, boss.y, boss.x + boss.size, boss.y + boss.size)
            if (RectF.intersects(birdRect, bossRect)) {
                playerHealth -= 35
                playerHitFrames = 12
                if (playerHealth <= 0) triggerDeath()
            }
            val psit = playerShots.iterator()
            while (psit.hasNext()) {
                val ps = psit.next()
                if (bossRect.contains(ps.x, ps.y)) {
                    val damage = if (ps.charType == CharacterType.HULK) 15 else 5
                    boss.hp -= damage
                    spawnParticles(ps.x, ps.y, getParticleColor(ps.charType), 8)
                    psit.remove()
                    if (boss.hp <= 0) {
                        score += 200
                        spawnParticles(boss.x + boss.size/2, boss.y + boss.size/2, Color.RED, 100)
                        activeBoss = null
                    }
                }
            }
        }

        val esit = enemyShots.iterator()
        while (esit.hasNext()) {
            val es = esit.next()
            if (es.isBomb) es.y += 12f else if (es.isGhostShot) { es.x += es.speed; es.y += sin(es.x / 30f) * 6f } else es.x += es.speed
            if (birdRect.contains(es.x, es.y)) {
                playerHealth -= if (es.isBomb) 20 else 10
                playerHitFrames = 10
                spawnParticles(es.x, es.y, Color.RED, 12)
                esit.remove()
                if (playerHealth <= 0) triggerDeath()
            } else if (es.x < 0 || es.y > screenHeight) esit.remove()
        }
    }

    private fun executeBossAttackPattern(boss: Boss) {
        val timer = boss.actionTimer
        when (boss.level) {
            1 -> { if (timer % 30 == 0) { enemyShots.add(Projectile(boss.x, boss.y + boss.size/2, -18f, false, CharacterType.BASICO)); enemyShots.add(Projectile(boss.x, boss.y + boss.size/2 - 40f, -16f, false, CharacterType.BASICO)); enemyShots.add(Projectile(boss.x, boss.y + boss.size/2 + 40f, -16f, false, CharacterType.BASICO)) } }
            2 -> { if (timer % 50 == 0) { val proj = Projectile(boss.x, boss.y + boss.size/2, -20f, false, CharacterType.BASICO); proj.y = birdY + birdSize/2; enemyShots.add(proj) } }
            3 -> { if (timer % 70 == 0) { val bomb = Projectile(boss.x, boss.y + boss.size/2, -12f, false, CharacterType.BASICO); bomb.isBomb = true; enemyShots.add(bomb) } }
            4 -> { if (timer % 80 == 0) { val web = Projectile(boss.x, (100..(screenHeight-200)).random().toFloat(), -15f, false, CharacterType.BASICO); web.isBomb = true; enemyShots.add(web) } }
            5 -> { val laserActive = (timer % 150) in 70..110; if (laserActive) { if (birdX + birdSize > boss.x - 800f && birdY + birdSize/2 in (boss.y + boss.size/2 - 40f)..(boss.y + boss.size/2 + 40f)) { playerHealth -= 2; playerHitFrames = 2; if (playerHealth <= 0) triggerDeath() } } }
            6 -> { if (timer % 90 == 0) { val wave = Projectile(boss.x, boss.y + boss.size/2, -10f, false, CharacterType.BASICO); wave.isBomb = true; enemyShots.add(wave) } }
            7 -> { if (timer % 60 == 0) { val batarang = Projectile(boss.x, boss.y + boss.size/2, -15f, false, CharacterType.BASICO); batarang.isGhostShot = true; enemyShots.add(batarang) } }
            8 -> { if (timer % 120 > 60) { val eyeLaserY = boss.y + boss.size/3; if (birdY + birdSize/2 in (eyeLaserY - 50f)..(eyeLaserY + 50f)) { playerHealth -= 3; playerHitFrames = 2; if (playerHealth <= 0) triggerDeath() } } }
            9 -> { if (timer % 50 == 0) { for (angle in 0 until 360 step 45) { val rad = Math.toRadians(angle.toDouble()); val vx = (cos(rad) * 14).toFloat(); val vy = (sin(rad) * 14).toFloat(); val proj = Projectile(boss.x, boss.y + boss.size/2, vx, false, CharacterType.BASICO); proj.vy = vy; proj.isGhostShot = true; enemyShots.add(proj) } } }
            10 -> { if (timer % 40 == 0) { val randAttack = (1..9).random(); boss.actionTimer = timer; if (randAttack == 1 || randAttack == 9) enemyShots.add(Projectile(boss.x, boss.y + boss.size/2, -18f, false, CharacterType.BASICO)) else if (randAttack == 3) { val bomb = Projectile(boss.x, boss.y + boss.size/2, -12f, false, CharacterType.BASICO); bomb.isBomb = true; enemyShots.add(bomb) } else enemyShots.add(Projectile(boss.x, birdY, -22f, false, CharacterType.BASICO)) } }
        }
    }

    private fun getParticleColor(type: CharacterType): Int = when (type) {
        CharacterType.DEADPOOL -> Color.RED; CharacterType.SPIDERMAN -> Color.BLUE; CharacterType.IRONMAN -> Color.CYAN; CharacterType.SHREK -> Color.parseColor("#8BC34A"); CharacterType.HULK -> Color.GREEN; CharacterType.SUPERMAN -> Color.RED; else -> Color.parseColor("#4CAF50")
    }

    private fun spawnParticles(x: Float, y: Float, color: Int, count: Int) { for (i in 0 until count) particles.add(Particle(x, y, color)) }

    private fun draw() {
        if (!surfaceHolder.surface.isValid) return
        canvas = surfaceHolder.lockCanvas()
        canvas?.let { c ->
            c.drawColor(Color.BLACK)
            if (gameState == GameState.START) drawStartScreen(c)
            else {
                drawBackground(c)
                if (gameState == GameState.CHARACTER_SELECTION) drawCharacterSelection(c)
                else if (gameState == GameState.MODE_SELECTION) drawModeSelection(c)
                else { drawGameContent(c); if (gameState == GameState.GAME_OVER) drawGameOver(c) }
            }
            for (p in particles) { uiPaint.color = p.color; c.drawCircle(p.x, p.y, p.size, uiPaint) }
            surfaceHolder.unlockCanvasAndPost(c)
        }
    }

    private fun drawBackground(c: Canvas) {
        val wF = screenWidth.toFloat(); val hF = screenHeight.toFloat()
        when (currentLevel) {
            1 -> drawBitmapBg(c, bgLvl1); 2 -> drawBitmapBg(c, bgLvl2); 3 -> drawBitmapBg(c, bgLvl4)
            4 -> { val grad = LinearGradient(0f, 0f, 0f, hF, intArrayOf(Color.parseColor("#0D47A1"), Color.parseColor("#002171"), Color.parseColor("#000a12")), null, Shader.TileMode.CLAMP); uiPaint.shader = grad; c.drawRect(0f, 0f, wF, hF, uiPaint) }
            5 -> { val grad = LinearGradient(0f, 0f, 0f, hF, intArrayOf(Color.parseColor("#E0F7FA"), Color.parseColor("#80DEEA"), Color.parseColor("#00838F")), null, Shader.TileMode.CLAMP); uiPaint.shader = grad; c.drawRect(0f, 0f, wF, hF, uiPaint) }
            6 -> { val grad = LinearGradient(0f, 0f, 0f, hF, intArrayOf(Color.parseColor("#FFF3E0"), Color.parseColor("#FFE082"), Color.parseColor("#FF8F00")), null, Shader.TileMode.CLAMP); uiPaint.shader = grad; c.drawRect(0f, 0f, wF, hF, uiPaint) }
            7 -> { val grad = LinearGradient(0f, 0f, 0f, hF, intArrayOf(Color.parseColor("#311B92"), Color.parseColor("#12005e"), Color.parseColor("#000000")), null, Shader.TileMode.CLAMP); uiPaint.shader = grad; c.drawRect(0f, 0f, wF, hF, uiPaint) }
            8 -> drawBitmapBg(c, bgLvl3); 9 -> drawBitmapBg(c, bgLvl9)
            10 -> { val rGrad = RadialGradient(wF/2, hF/2, wF * 0.8f, intArrayOf(Color.parseColor("#3E2723"), Color.parseColor("#1A0000"), Color.parseColor("#000000")), null, Shader.TileMode.CLAMP); uiPaint.shader = rGrad; c.drawRect(0f, 0f, wF, hF, uiPaint) }
        }
        for (ep in environmentalParticles) { uiPaint.shader = null; uiPaint.color = ep.color; c.drawCircle(ep.x, ep.y, ep.size, uiPaint) }
    }

    private fun drawBitmapBg(c: Canvas, bg: Bitmap?) {
        if (bg != null) { val src = Rect(0, 0, bg.width, bg.height); c.drawBitmap(bg, src, RectF(backgroundScroll, 0f, backgroundScroll + screenWidth, screenHeight.toFloat()), birdPaint); c.drawBitmap(bg, src, RectF(backgroundScroll + screenWidth, 0f, backgroundScroll + 2 * screenWidth, screenHeight.toFloat()), birdPaint) } else c.drawColor(Color.DKGRAY)
    }

    private fun drawGameContent(c: Canvas) {
        if (selectedMode == GameMode.FLAPPY) {
            for (p in pipes) {
                val topGrad = LinearGradient(p.x, 0f, p.x + pipeWidth, 0f, intArrayOf(Color.parseColor("#4CAF50"), Color.parseColor("#8BC34A"), Color.parseColor("#2E7D32")), null, Shader.TileMode.CLAMP)
                pipePaint.shader = topGrad
                c.drawRoundRect(p.x, 0f, p.x + pipeWidth, p.topHeight, 15f, 15f, pipePaint)
                c.drawRoundRect(p.x - 15, p.topHeight - 60, p.x + pipeWidth + 15, p.topHeight, 10f, 10f, pipePaint)
                c.drawRoundRect(p.x, p.topHeight + pipeGap, p.x + pipeWidth, screenHeight.toFloat(), 15f, 15f, pipePaint)
                c.drawRoundRect(p.x - 15, p.topHeight + pipeGap, p.x + pipeWidth + 15, p.topHeight + pipeGap + 60, 10f, 10f, pipePaint)
            }
        } else {
            for (e in enemies) {
                val sizeEnemy = if (e.type == EnemyType.SHIELD) 180f else if (e.type == EnemyType.BOMBER) 200f else 140f
                enemyBitmap?.let {
                    c.save()
                    val filterColor = if (e.type == EnemyType.KAMIKAZE) Color.RED else if (e.type == EnemyType.SHIELD) Color.YELLOW else if (e.type == EnemyType.BOMBER) Color.WHITE else if (e.type == EnemyType.GHOST) Color.CYAN else Color.TRANSPARENT
                    if (filterColor != Color.TRANSPARENT) enemyPaint.colorFilter = PorterDuffColorFilter(filterColor, PorterDuff.Mode.SRC_ATOP) else enemyPaint.colorFilter = null
                    enemyPaint.alpha = if (e.type == EnemyType.GHOST) 130 else 255
                    c.drawBitmap(it, null, RectF(e.x, e.y, e.x + sizeEnemy, e.y + sizeEnemy), enemyPaint)
                    c.restore()
                } ?: c.drawRect(e.x, e.y, e.x + sizeEnemy, e.y + sizeEnemy, Paint().apply { color = Color.MAGENTA })
            }
            activeBoss?.let { boss ->
                c.save()
                val bossCharType = when (boss.level) { 1 -> CharacterType.DEADPOOL; 3 -> CharacterType.SHREK; 4 -> CharacterType.SPIDERMAN; 5 -> CharacterType.IRONMAN; 6 -> CharacterType.HULK; 7 -> CharacterType.MORCEGO; 8 -> CharacterType.SUPERMAN; else -> null }
                val bossBmp = if (bossCharType != null) characterBitmaps[bossCharType] else bossBitmap
                enemyPaint.colorFilter = PorterDuffColorFilter(Color.RED, PorterDuff.Mode.SRC_ATOP)
                enemyPaint.alpha = 255
                if (bossBmp != null) c.drawBitmap(bossBmp, null, RectF(boss.x, boss.y, boss.x + boss.size, boss.y + boss.size), enemyPaint) else c.drawRect(boss.x, boss.y, boss.x + boss.size, boss.y + boss.size, Paint().apply { color = Color.RED })
                c.restore(); enemyPaint.colorFilter = null
                val barW = 600f; val left = screenWidth / 2f - barW / 2; val top = 180f; val fillW = barW * (boss.hp / boss.maxHp.toFloat())
                uiPaint.color = Color.DKGRAY; c.drawRoundRect(left, top, left + barW, top + 25, 12f, 12f, uiPaint)
                uiPaint.color = Color.RED; c.drawRoundRect(left, top, left + fillW, top + 25, 12f, 12f, uiPaint)
                textPaint.textSize = 35f; c.drawText("CHEFÃO LEVEL ${boss.level} (Maligno)", screenWidth/2f, top - 15, textPaint)
                if (boss.level == 5 && (boss.actionTimer % 150) in 70..110) { uiPaint.color = Color.argb(180, 0, 229, 255); c.drawRect(0f, boss.y + boss.size/2 - 40f, boss.x, boss.y + boss.size/2 + 40f, uiPaint); uiPaint.color = Color.WHITE; c.drawRect(0f, boss.y + boss.size/2 - 15f, boss.x, boss.y + boss.size/2 + 15f, uiPaint) }
            }
            for (s in playerShots) drawCustomProjectile(c, s)
            for (s in enemyShots) c.drawCircle(s.x, s.y, 14f, enemyShotPaint)
        }
        drawBird(c)
        textPaint.textSize = 80f; textPaint.color = Color.WHITE; c.drawText("Nível: $currentLevel  Score: $score", screenWidth / 2f, 100f, textPaint)
    }

    private fun drawCustomProjectile(c: Canvas, p: Projectile) {
        shotPaint.shader = null
        when (p.charType) {
            CharacterType.DEADPOOL -> { shotPaint.color = Color.YELLOW; shotPaint.strokeWidth = 6f; c.drawLine(p.x - 20, p.y, p.x + 20, p.y, shotPaint) }
            CharacterType.SPIDERMAN -> { shotPaint.color = Color.WHITE; c.drawCircle(p.x, p.y, 16f, shotPaint); shotPaint.color = Color.parseColor("#E0E0E0"); shotPaint.style = Paint.Style.STROKE; shotPaint.strokeWidth = 3f; c.drawCircle(p.x, p.y, 22f, shotPaint); shotPaint.style = Paint.Style.FILL }
            CharacterType.IRONMAN -> { shotPaint.color = Color.CYAN; c.drawRoundRect(p.x - 30, p.y - 8, p.x + 30, p.y + 8, 8f, 8f, shotPaint) }
            CharacterType.SHREK -> { shotPaint.color = Color.parseColor("#7CB342"); c.drawCircle(p.x, p.y, 20f, shotPaint) }
            CharacterType.HULK -> { shotPaint.color = Color.parseColor("#4CAF50"); c.drawCircle(p.x, p.y, 35f, shotPaint) }
            CharacterType.SUPERMAN -> { shotPaint.color = Color.RED; shotPaint.strokeWidth = 10f; c.drawLine(p.x - 40, p.y, p.x + 40, p.y, shotPaint) }
            else -> { shotPaint.color = Color.parseColor("#4CAF50"); c.drawCircle(p.x, p.y, 18f, shotPaint) }
        }
    }

    private fun drawStartScreen(c: Canvas) {
        splashBitmap?.let { c.drawBitmap(it, null, Rect(0, 0, screenWidth, screenHeight), null) } ?: c.drawColor(Color.BLACK)
        c.drawColor(Color.argb(135, 0, 0, 0))
        textPaint.textSize = 140f; textPaint.color = Color.parseColor("#FF5722"); c.drawText("VULTURE CHAOS", screenWidth / 2f, screenHeight / 2.7f, textPaint)
        textPaint.textSize = 138f; textPaint.color = Color.WHITE; c.drawText("VULTURE CHAOS", screenWidth / 2f - 4, screenHeight / 2.7f - 4, textPaint)
        textPaint.textSize = 55f; val alpha = (sin(System.currentTimeMillis() / 200.0) * 127 + 128).toInt(); textPaint.color = Color.argb(alpha, 255, 255, 255); c.drawText("TOQUE PARA ENTRAR NO CAOS", screenWidth / 2f, screenHeight / 2f + 150f, textPaint)
    }

    private fun drawCharacterSelection(c: Canvas) {
        c.drawColor(Color.argb(245, 12, 12, 22)); textPaint.textSize = 80f; textPaint.color = Color.WHITE; c.drawText("SELECIONE O SEU URUBU", screenWidth / 2f, 130f, textPaint)
        val size = CharacterType.values().size; val itemsPerPage = 4; val page = selectedCharacter.ordinal / itemsPerPage; val startIdx = page * itemsPerPage
        val itemW = 400f; val itemH = 340f; val startY = 220f
        for (i in 0 until itemsPerPage) {
            val charIdx = startIdx + i; if (charIdx >= size) break; val charType = CharacterType.values()[charIdx]
            val col = i % 2; val row = i / 2; val xCenter = if (col == 0) screenWidth / 3f else 2 * screenWidth / 3f; val yCenter = startY + row * (itemH + 60f) + itemH / 2
            val r = RectF(xCenter - itemW/2, yCenter - itemH/2, xCenter + itemW/2, yCenter + itemH/2); drawCharOption(c, r, charType.displayName, characterBitmaps[charType], selectedCharacter == charType, charType.description)
        }
        textPaint.textSize = 40f; textPaint.color = Color.parseColor("#B0BEC5"); c.drawText("Página ${page + 1} de 2  (Toque em um Card para Escolher)", screenWidth/2f, screenHeight - 210f, textPaint)
        val btnRect = RectF(screenWidth/2f - 250f, screenHeight - 160f, screenWidth/2f + 250f, screenHeight - 60f); uiPaint.color = Color.parseColor("#4CAF50"); c.drawRoundRect(btnRect, 50f, 50f, uiPaint)
        textPaint.textSize = 45f; textPaint.color = Color.WHITE; c.drawText("CONFIRMAR SELEÇÃO", btnRect.centerX(), btnRect.centerY() + 15, textPaint)
    }

    private fun drawModeSelection(c: Canvas) {
        c.drawColor(Color.argb(240, 15, 15, 25)); textPaint.textSize = 90f; textPaint.color = Color.WHITE; c.drawText("MODO DE JOGO", screenWidth / 2f, 180f, textPaint)
        val itemW = 500f; val cy = screenHeight / 2f; val r1 = RectF(screenWidth/3f - itemW/2, cy-180, screenWidth/3f + itemW/2, cy+180); val r2 = RectF(2*screenWidth/3f - itemW/2, cy-180, 2*screenWidth/3f + itemW/2, cy+180)
        uiPaint.style = Paint.Style.FILL; uiPaint.color = Color.parseColor(if (selectedMode == GameMode.FLAPPY) "#006064" else "#212121"); c.drawRoundRect(r1, 30f, 30f, uiPaint); uiPaint.style = Paint.Style.STROKE; uiPaint.strokeWidth = 8f; uiPaint.color = Color.parseColor(if (selectedMode == GameMode.FLAPPY) "#00E5FF" else "#757575"); c.drawRoundRect(r1, 30f, 30f, uiPaint)
        textPaint.textSize = 65f; textPaint.color = Color.WHITE; c.drawText("FLAPPY", r1.centerX(), r1.centerY() - 30, textPaint); textPaint.textSize = 30f; textPaint.color = Color.parseColor("#B0BEC5"); c.drawText("Física padrão irritante,", r1.centerX(), r1.centerY() + 30, textPaint); c.drawText("desvie dos obstáculos.", r1.centerX(), r1.centerY() + 70, textPaint)
        uiPaint.style = Paint.Style.FILL; uiPaint.color = Color.parseColor(if (selectedMode == GameMode.CHAOS) "#4a0007" else "#212121"); c.drawRoundRect(r2, 30f, 30f, uiPaint); uiPaint.style = Paint.Style.STROKE; uiPaint.strokeWidth = 8f; uiPaint.color = Color.parseColor(if (selectedMode == GameMode.CHAOS) "#FF1744" else "#757575"); c.drawRoundRect(r2, 30f, 30f, uiPaint)
        textPaint.textSize = 65f; textPaint.color = Color.WHITE; c.drawText("CHAOS", r2.centerX(), r2.centerY() - 30, textPaint); textPaint.textSize = 30f; textPaint.color = Color.parseColor("#B0BEC5"); c.drawText("Voo livre total, vômito,", r2.centerX(), r2.centerY() + 30, textPaint); c.drawText("inimigos e chefões insanos.", r2.centerX(), r2.centerY() + 70, textPaint)
        val btnRect = RectF(screenWidth/2f - 200f, screenHeight - 180f, screenWidth/2f + 200f, screenHeight - 80f); uiPaint.style = Paint.Style.FILL; uiPaint.color = Color.parseColor("#E65100"); c.drawRoundRect(btnRect, 50f, 50f, uiPaint); textPaint.textSize = 45f; textPaint.color = Color.WHITE; c.drawText("DECOLAR", btnRect.centerX(), btnRect.centerY() + 15, textPaint)
    }

    private fun drawBird(c: Canvas) {
        c.save(); var squashX = 1.0f; var squashY = 1.0f
        if (!isDying && selectedMode == GameMode.FLAPPY) { val velFactor = (birdVelocity / 35f).coerceIn(-0.15f, 0.15f); squashY = 1.0f + velFactor; squashX = 1.0f - velFactor }
        if (isDying) c.rotate(deathAngle, birdX + birdSize / 2, birdY + birdSize / 2) else if (selectedMode == GameMode.FLAPPY) c.rotate((birdVelocity * 1.8f).coerceIn(-35f, 40f), birdX + birdSize / 2, birdY + birdSize / 2)
        if (playerHitFrames > 0 && playerHitFrames % 2 == 0) birdPaint.colorFilter = PorterDuffColorFilter(Color.RED, PorterDuff.Mode.SRC_ATOP) else birdPaint.colorFilter = null
        val flyBmp = characterFlyBitmaps[selectedCharacter]; val staticBmp = characterBitmaps[selectedCharacter]
        c.scale(squashX, squashY, birdX + birdSize / 2, birdY + birdSize / 2)
        if (flyBmp != null) { val fW = flyBmp.width / totalFrames; val src = Rect(currentFrame * fW, 0, (currentFrame + 1) * fW, flyBmp.height); val destRect = RectF(birdX, birdY, birdX + birdSize, birdY + birdSize); if (playerAttackFrames > 0) destRect.offset(10f, -5f); c.drawBitmap(flyBmp, src, destRect, birdPaint) } else if (staticBmp != null) { drawProgrammaticWings(c, birdX, birdY); val destRect = RectF(birdX, birdY, birdX + birdSize, birdY + birdSize); if (playerAttackFrames > 0) destRect.offset(10f, -5f); c.drawBitmap(staticBmp, null, destRect, birdPaint) }
        c.restore(); birdPaint.colorFilter = null
    }

    private fun drawProgrammaticWings(c: Canvas, bx: Float, by: Float) {
        c.save(); val wingX = bx + birdSize * 0.35f; val wingY = by + birdSize * 0.55f; val wingAngle = sin(System.currentTimeMillis() * 0.02) * 40f; c.rotate(wingAngle, wingX, wingY)
        uiPaint.shader = null; uiPaint.style = Paint.Style.FILL; uiPaint.color = when (selectedCharacter) { CharacterType.IRONMAN -> Color.parseColor("#B71C1C"); CharacterType.SHREK -> Color.parseColor("#558B2F"); CharacterType.HULK -> Color.parseColor("#4A148C"); CharacterType.SUPERMAN -> Color.parseColor("#D50000"); CharacterType.DEADPOOL -> Color.parseColor("#212121"); else -> Color.parseColor("#1C1C1C") }
        val wingRect = RectF(wingX - 100f, wingY - 30f, wingX + 15f, wingY + 30f); c.drawOval(wingRect, uiPaint)
        if (selectedCharacter == CharacterType.SPIDERMAN) { uiPaint.style = Paint.Style.STROKE; uiPaint.color = Color.BLACK; uiPaint.strokeWidth = 3f; c.drawOval(wingRect, uiPaint) }
        c.restore()
    }

    private fun drawCharOption(c: Canvas, r: RectF, name: String, b: Bitmap?, sel: Boolean, desc: String) {
        uiPaint.style = Paint.Style.FILL; uiPaint.color = Color.parseColor(if (sel) "#1B5E20" else "#212121"); c.drawRoundRect(r, 25f, 25f, uiPaint); uiPaint.style = Paint.Style.STROKE; uiPaint.strokeWidth = 6f; uiPaint.color = Color.parseColor(if (sel) "#4CAF50" else "#616161"); c.drawRoundRect(r, 25f, 25f, uiPaint)
        b?.let { c.drawBitmap(it, null, RectF(r.left + 90f, r.top + 25f, r.right - 90f, r.bottom - 125f), null) }
        textPaint.textSize = 34f; textPaint.color = Color.WHITE; c.drawText(name, r.centerX(), r.bottom - 75f, textPaint); textPaint.textSize = 21f; textPaint.color = Color.parseColor("#B0BEC5"); c.drawText(desc, r.centerX(), r.bottom - 30f, textPaint)
    }

    private fun drawGameOver(c: Canvas) {
        c.drawColor(Color.argb(195, 0, 0, 0)); textPaint.textSize = 110f; textPaint.color = Color.RED; c.drawText("URUBU ABATIDO", screenWidth / 2f, screenHeight / 2.5f, textPaint)
        textPaint.textSize = 65f; textPaint.color = Color.WHITE; c.drawText("Pontuação Final: $score", screenWidth / 2f, screenHeight / 2f, textPaint); textPaint.textSize = 45f; textPaint.color = Color.parseColor("#FFCC80"); c.drawText("Toque na tela para voltar e tentar novamente", screenWidth / 2f, screenHeight / 2f + 140f, textPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        performClick(); val x = event.x; val y = event.y
        if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
            when (gameState) {
                GameState.START -> gameState = GameState.CHARACTER_SELECTION
                GameState.CHARACTER_SELECTION -> {
                    val btnRect = RectF(screenWidth/2f - 250f, screenHeight - 160f, screenWidth/2f + 250f, screenHeight - 60f)
                    if (btnRect.contains(x, y)) gameState = GameState.MODE_SELECTION else {
                        val page = selectedCharacter.ordinal / 4; val startIdx = page * 4; val itemW = 400f; val itemH = 340f; val startY = 220f
                        for (i in 0 until 4) {
                            val charIdx = startIdx + i; if (charIdx >= CharacterType.values().size) break
                            val col = i % 2; val row = i / 2; val xCenter = if (col == 0) screenWidth / 3f else 2 * screenWidth / 3f; val yCenter = startY + row * (itemH + 60f) + itemH / 2; val r = RectF(xCenter - itemW/2, yCenter - itemH/2, xCenter + itemW/2, yCenter + itemH/2)
                            if (r.contains(x, y)) { selectedCharacter = CharacterType.values()[charIdx]; break }
                        }
                        if (y > startY && y < screenHeight - 200f && !btnRect.contains(x, y)) {
                            val curPage = selectedCharacter.ordinal / 4
                            if (x < screenWidth / 5f) selectedCharacter = CharacterType.values()[((curPage - 1).coerceIn(0, 1) * 4)] else if (x > 4 * screenWidth / 5f) selectedCharacter = CharacterType.values()[((curPage + 1).coerceIn(0, 1) * 4)]
                        }
                    }
                }
                GameState.MODE_SELECTION -> {
                    val btnRect = RectF(screenWidth/2f - 200f, screenHeight - 180f, screenWidth/2f + 200f, screenHeight - 80f)
                    if (btnRect.contains(x, y)) { resetGame(); gameState = GameState.PLAYING } else if (x < screenWidth / 2f) selectedMode = GameMode.FLAPPY else selectedMode = GameMode.CHAOS
                }
                GameState.PLAYING -> {
                    if (isDying) return true
                    if (selectedMode == GameMode.FLAPPY) { if (event.action == MotionEvent.ACTION_DOWN) birdVelocity = jumpStrength } else { targetX = x - birdSize / 2; targetY = y - birdSize / 2 }
                }
                GameState.GAME_OVER -> gameState = GameState.START
            }
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    data class Pipe(var x: Float, val topHeight: Float, var passed: Boolean = false)
    
    data class Enemy(var x: Float, var y: Float, val type: EnemyType, var hp: Int, val startY: Float)
    
    data class Projectile(var x: Float, var y: Float, val speed: Float, val isPlayer: Boolean, val charType: CharacterType, var vy: Float = 0f, var isBomb: Boolean = false, var isGhostShot: Boolean = false)
    
    class Particle(var x: Float, var y: Float, val color: Int) {
        var vx = (Math.random() * 12 - 6).toFloat(); var vy = (Math.random() * 12 - 6).toFloat(); var size = (Math.random() * 10 + 6).toFloat(); var life = 1.0f; private val decay = (Math.random() * 0.04 + 0.02).toFloat()
        fun update() { x += vx; y += vy; vy += 0.2f; life -= decay; size *= 0.95f }
    }

    class EnvParticle(var x: Float, var y: Float, val vx: Float, val vy: Float, val color: Int, val size: Float)

    class Boss(var x: Float, var y: Float, val level: Int) {
        var hp = 100 + level * 70; val maxHp = hp; val size = 380f; var dy = (5f + level).coerceAtMost(18f); var angle = 0f; var actionTimer = 0
        fun update(screenWidth: Int, screenHeight: Int, playerY: Float) {
            x += ((screenWidth - size - 140f) - x) * 0.05f; y += dy
            if (y < 120f || y > screenHeight - size - 180f) dy = -dy
            angle += 0.05f; actionTimer++
        }
    }
}
