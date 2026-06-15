package com.example.vulturechaos

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.abs

/**
 * GameView: O Caos em estado puro e de alta qualidade visual.
 * Arnaldo, preparamos o seu urubu para o estrelato, com física melhorada,
 * inimigos estilosos, chefões robóticos e efeitos dignos de console.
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

    private var gameState = GameState.START
    private var selectedMode = GameMode.FLAPPY
    private var selectedCharacter = CharacterType.BASICO
    
    private var gameThread: Thread? = null
    private var isPlaying = false
    private val surfaceHolder: SurfaceHolder = holder
    private var canvas: Canvas? = null

    // Tintas para pintar o desastre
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

    private var screenWidth = 0
    private var screenHeight = 0

    // Jogador
    private var birdX = 0f
    private var birdY = 0f
    private var birdVelocity = 0f
    private val birdSize = 180f
    private val gravity = 1.3f
    private val jumpStrength = -26f
    
    // Feedback visual do jogador
    private var playerHitFrames = 0
    private var playerAttackFrames = 0
    private var isDying = false
    private var deathAngle = 0f

    // Alvo do toque no modo CHAOS
    private var targetX = 0f
    private var targetY = 0f

    // Animação
    private var currentFrame = 0
    private val totalFrames = 6 
    private var frameTicker = 0
    private val frameDelay = 4

    // Níveis
    private var currentLevel = 1
    private var levelProgress = 0
    private var backgroundScroll = 0f

    // Elementos do Jogo
    private val pipes = mutableListOf<Pipe>()
    private val enemies = mutableListOf<Enemy>()
    private val playerShots = mutableListOf<Projectile>()
    private val enemyShots = mutableListOf<Projectile>()
    private val particles = mutableListOf<Particle>()
    
    private var activeBoss: Boss? = null

    private val pipeWidth = 240f
    private val pipeGap = 450f
    private var pipeSpeed = 16f
    private var score = 0
    private var playerHealth = 100

    // Timers
    private var lastShotTime = 0L
    private var lastEnemyTime = 0L

    // Recursos
    private var splashBitmap: Bitmap? = null
    private var bgLvl1: Bitmap? = null
    private var bgLvl2: Bitmap? = null
    private var bgLvl3: Bitmap? = null
    private var enemyRawBitmap: Bitmap? = null
    private var bossRawBitmap: Bitmap? = null
    private var enemyBitmap: Bitmap? = null
    private var bossBitmap: Bitmap? = null

    // Bitmaps dos Personagens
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
            
            enemyRawBitmap = loadResBitmap("enemy_basic")
            bossRawBitmap = loadResBitmap("boss_lvl2")
            
            enemyRawBitmap?.let { enemyBitmap = removeCheckers(it) }
            bossRawBitmap?.let { bossBitmap = removeCheckers(it) }

            // Carregar skins e aplicar Chroma-Key / Transparência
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

    // Processa a imagem removendo o quadriculado de IA e também verde (chroma key)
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
            
            // Detecta branco puro
            val isWhite = r > 235 && g > 235 && b > 235
            // Detecta cinza claro do quadriculado
            val isGray = r in 180..218 && g in 180..218 && b in 180..218 && abs(r - g) < 8 && abs(g - b) < 8
            // Detecta fundo verde chroma key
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
        var retry = true
        while (retry) {
            try {
                gameThread?.join()
                retry = false
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
    }

    private fun resetGame() {
        birdX = screenWidth / 4f
        birdY = screenHeight / 2f
        targetX = birdX
        targetY = birdY
        birdVelocity = 0f
        score = 0
        currentLevel = 1
        levelProgress = 0
        playerHealth = 100
        isDying = false
        deathAngle = 0f
        playerHitFrames = 0
        playerAttackFrames = 0
        pipeSpeed = 16f
        pipes.clear()
        enemies.clear()
        playerShots.clear()
        enemyShots.clear()
        particles.clear()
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
        enemies.add(Enemy(screenWidth.toFloat(), y))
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
        if (frameTicker >= frameDelay) {
            frameTicker = 0
            currentFrame = (currentFrame + 1) % totalFrames
        }

        if (playerHitFrames > 0) playerHitFrames--
        if (playerAttackFrames > 0) playerAttackFrames--

        val pit = particles.iterator()
        while (pit.hasNext()) {
            val p = pit.next()
            p.update()
            if (p.life <= 0) pit.remove()
        }

        if (gameState != GameState.PLAYING) return

        if (isDying) {
            deathAngle += 15f
            birdY += 20f
            if (birdY > screenHeight) {
                gameState = GameState.GAME_OVER
            }
            return
        }

        if (selectedMode == GameMode.FLAPPY) {
            updateFlappy()
        } else {
            updateChaos()
        }
    }

    private fun triggerDeath() {
        isDying = true
        spawnParticles(birdX + birdSize/2, birdY + birdSize/2, Color.BLACK, 40)
        spawnParticles(birdX + birdSize/2, birdY + birdSize/2, Color.RED, 15)
    }

    private fun updateFlappy() {
        birdVelocity += gravity
        birdY += birdVelocity
        if (birdY < 0) birdY = 0f
        if (birdY > screenHeight - birdSize) {
            triggerDeath()
        }

        pipeSpeed = 16f + (currentLevel - 1) * 3f

        val it = pipes.iterator()
        val birdRect = RectF(birdX + 40, birdY + 40, birdX + birdSize - 40, birdY + birdSize - 40)
        while (it.hasNext()) {
            val p = it.next()
            p.x -= pipeSpeed
            if (RectF.intersects(birdRect, RectF(p.x, 0f, p.x + pipeWidth, p.topHeight)) ||
                RectF.intersects(birdRect, RectF(p.x, p.topHeight + pipeGap, p.x + pipeWidth, screenHeight.toFloat()))) {
                triggerDeath()
            }
            if (!p.passed && birdX > p.x + pipeWidth) {
                score++
                levelProgress++
                if (levelProgress >= 5) {
                    levelProgress = 0
                    if (currentLevel < 3) {
                        currentLevel++
                        spawnParticles(birdX, birdY, Color.CYAN, 30)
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

        // Cadência de tiro baseada no personagem
        val now = System.currentTimeMillis()
        val shotCooldown = when (selectedCharacter) {
            CharacterType.DEADPOOL -> 180L // Deadpool atira muito rápido!
            CharacterType.HULK -> 700L // Hulk é devagar, mas bate pesado
            CharacterType.IRONMAN -> 280L // Laser constante
            else -> 350L
        }

        if (now - lastShotTime > shotCooldown) {
            playerShots.add(Projectile(birdX + birdSize, birdY + birdSize/2 - 10, 26f, true, selectedCharacter))
            playerAttackFrames = 5
            lastShotTime = now
        }

        if (score >= 100 && currentLevel == 1) {
            currentLevel = 2
            activeBoss = Boss(screenWidth.toFloat(), screenHeight / 3f)
            spawnParticles(screenWidth / 2f, screenHeight / 2f, Color.RED, 50)
        } else if (score >= 250 && currentLevel == 2 && activeBoss == null) {
            currentLevel = 3
        }

        if (activeBoss == null) {
            val spawnRate = if (currentLevel == 3) 1000 else 1600
            if (now - lastEnemyTime > spawnRate) {
                spawnEnemy()
                lastEnemyTime = now
            }
        }

        val sit = playerShots.iterator()
        while (sit.hasNext()) {
            val s = sit.next()
            s.x += s.speed
            if (s.x > screenWidth) sit.remove()
        }

        val eit = enemies.iterator()
        val birdRect = RectF(birdX + 35, birdY + 35, birdX + birdSize - 35, birdY + birdSize - 35)
        while (eit.hasNext()) {
            val e = eit.next()
            e.x -= (10f + currentLevel * 2f)

            if (Math.random() < 0.015) {
                enemyShots.add(Projectile(e.x, e.y + 40, -16f, false, CharacterType.BASICO))
            }

            val eRect = RectF(e.x, e.y, e.x + 130f, e.y + 130f)
            
            if (RectF.intersects(birdRect, eRect)) {
                playerHealth -= 20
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
                    val damage = if (ps.charType == CharacterType.HULK) 2 else 1
                    e.hp -= damage
                    spawnParticles(ps.x, ps.y, getParticleColor(ps.charType), 12)
                    psit.remove()
                    if (e.hp <= 0) {
                        score += 10
                        spawnParticles(e.x + 65, e.y + 65, Color.parseColor("#9C27B0"), 20)
                        eit.remove()
                    }
                    break
                }
            }
            if (e.x + 130 < 0) eit.remove()
        }

        activeBoss?.let { boss ->
            boss.update(screenWidth, screenHeight)
            
            if (Math.random() < 0.05) {
                enemyShots.add(Projectile(boss.x, boss.y + 100, -20f, false, CharacterType.BASICO))
            }

            val bossRect = RectF(boss.x, boss.y, boss.x + boss.size, boss.y + boss.size)
            if (RectF.intersects(birdRect, bossRect)) {
                playerHealth -= 30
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
                        score += 150
                        spawnParticles(boss.x + boss.size/2, boss.y + boss.size/2, Color.RED, 80)
                        activeBoss = null
                    }
                }
            }
        }

        val esit = enemyShots.iterator()
        while (esit.hasNext()) {
            val es = esit.next()
            es.x += es.speed
            if (birdRect.contains(es.x, es.y)) {
                playerHealth -= 10
                playerHitFrames = 10
                spawnParticles(es.x, es.y, Color.RED, 8)
                esit.remove()
                if (playerHealth <= 0) triggerDeath()
            } else if (es.x < 0) esit.remove()
        }
    }

    private fun getParticleColor(type: CharacterType): Int {
        return when (type) {
            CharacterType.DEADPOOL -> Color.RED
            CharacterType.SPIDERMAN -> Color.BLUE
            CharacterType.IRONMAN -> Color.CYAN
            CharacterType.SHREK -> Color.parseColor("#8BC34A")
            CharacterType.HULK -> Color.GREEN
            CharacterType.SUPERMAN -> Color.RED
            else -> Color.parseColor("#4CAF50")
        }
    }

    private fun spawnParticles(x: Float, y: Float, color: Int, count: Int) {
        for (i in 0 until count) {
            particles.add(Particle(x, y, color))
        }
    }

    private fun draw() {
        if (!surfaceHolder.surface.isValid) return
        canvas = surfaceHolder.lockCanvas()
        canvas?.let { c ->
            c.drawColor(Color.BLACK)
            
            if (gameState == GameState.START) {
                drawStartScreen(c)
            } else {
                drawBackground(c)
                
                if (gameState == GameState.CHARACTER_SELECTION) {
                    drawCharacterSelection(c)
                } else if (gameState == GameState.MODE_SELECTION) {
                    drawModeSelection(c)
                } else {
                    drawGameContent(c)
                    if (gameState == GameState.GAME_OVER) drawGameOver(c)
                }
            }
            
            for (p in particles) {
                uiPaint.color = p.color
                c.drawCircle(p.x, p.y, p.size, uiPaint)
            }

            surfaceHolder.unlockCanvasAndPost(c)
        }
    }

    private fun drawBackground(c: Canvas) {
        val bg = when (currentLevel) {
            1 -> bgLvl1
            2 -> bgLvl2
            else -> bgLvl3
        }
        
        if (bg != null) {
            val src = Rect(0, 0, bg.width, bg.height)
            c.drawBitmap(bg, src, RectF(backgroundScroll, 0f, backgroundScroll + screenWidth, screenHeight.toFloat()), birdPaint)
            c.drawBitmap(bg, src, RectF(backgroundScroll + screenWidth, 0f, backgroundScroll + 2 * screenWidth, screenHeight.toFloat()), birdPaint)
        } else {
            c.drawColor(Color.parseColor(if (selectedMode == GameMode.CHAOS) "#1A237E" else "#0288D1"))
        }
    }

    private fun drawGameContent(c: Canvas) {
        if (selectedMode == GameMode.FLAPPY) {
            for (p in pipes) {
                val topGrad = LinearGradient(p.x, 0f, p.x + pipeWidth, 0f, 
                    intArrayOf(Color.parseColor("#4CAF50"), Color.parseColor("#8BC34A"), Color.parseColor("#2E7D32")),
                    null, Shader.TileMode.CLAMP)
                pipePaint.shader = topGrad
                
                c.drawRoundRect(p.x, 0f, p.x + pipeWidth, p.topHeight, 15f, 15f, pipePaint)
                c.drawRoundRect(p.x - 15, p.topHeight - 60, p.x + pipeWidth + 15, p.topHeight, 10f, 10f, pipePaint)

                c.drawRoundRect(p.x, p.topHeight + pipeGap, p.x + pipeWidth, screenHeight.toFloat(), 15f, 15f, pipePaint)
                c.drawRoundRect(p.x - 15, p.topHeight + pipeGap, p.x + pipeWidth + 15, p.topHeight + pipeGap + 60, 10f, 10f, pipePaint)
            }
        } else {
            for (e in enemies) {
                enemyBitmap?.let {
                    c.drawBitmap(it, null, RectF(e.x, e.y, e.x + 130f, e.y + 130f), null)
                } ?: c.drawRect(e.x, e.y, e.x + 100, e.y + 100, Paint().apply { color = Color.MAGENTA })
            }
            
            activeBoss?.let { boss ->
                bossBitmap?.let {
                    c.drawBitmap(it, null, RectF(boss.x, boss.y, boss.x + boss.size, boss.y + boss.size), null)
                } ?: c.drawRect(boss.x, boss.y, boss.x + boss.size, boss.y + boss.size, Paint().apply { color = Color.RED })
                
                val barW = 500f
                val left = screenWidth / 2f - barW / 2
                val top = 180f
                val fillW = barW * (boss.hp / 100f)
                uiPaint.color = Color.DKGRAY
                c.drawRoundRect(left, top, left + barW, top + 25, 12f, 12f, uiPaint)
                uiPaint.color = Color.RED
                c.drawRoundRect(left, top, left + fillW, top + 25, 12f, 12f, uiPaint)
                textPaint.textSize = 35f
                c.drawText("CHEFÃO CIBERNÉTICO", screenWidth/2f, top - 15, textPaint)
            }

            // Tiros customizados de acordo com a skin do Urubu
            for (s in playerShots) {
                drawCustomProjectile(c, s)
            }
            for (s in enemyShots) c.drawCircle(s.x, s.y, 14f, enemyShotPaint)
            
            val healthWidth = (screenWidth / 3.5f) * (playerHealth / 100f)
            uiPaint.shader = null
            uiPaint.color = Color.parseColor("#37474F")
            c.drawRoundRect(60f, 60f, 60f + (screenWidth / 3.5f), 95f, 15f, 15f, uiPaint)
            uiPaint.color = if (playerHealth > 40) Color.parseColor("#4CAF50") else Color.parseColor("#F44336")
            c.drawRoundRect(65f, 65f, 65f + healthWidth - 10f, 90f, 10f, 10f, uiPaint)
        }

        drawBird(c)
        textPaint.textSize = 80f
        textPaint.color = Color.WHITE
        c.drawText("Score: $score", screenWidth / 2f, 100f, textPaint)
    }

    private fun drawCustomProjectile(c: Canvas, p: Projectile) {
        shotPaint.shader = null
        when (p.charType) {
            CharacterType.DEADPOOL -> {
                // Tiros de bala rápida (Linhas amarelas)
                shotPaint.color = Color.YELLOW
                shotPaint.strokeWidth = 6f
                c.drawLine(p.x - 20, p.y, p.x + 20, p.y, shotPaint)
            }
            CharacterType.SPIDERMAN -> {
                // Teias (Círculos brancos envoltos de linhas)
                shotPaint.color = Color.WHITE
                c.drawCircle(p.x, p.y, 16f, shotPaint)
                shotPaint.color = Color.parseColor("#E0E0E0")
                shotPaint.style = Paint.Style.STROKE
                shotPaint.strokeWidth = 3f
                c.drawCircle(p.x, p.y, 22f, shotPaint)
                shotPaint.style = Paint.Style.FILL
            }
            CharacterType.IRONMAN -> {
                // Laser repulsor azul neon
                shotPaint.color = Color.CYAN
                c.drawRoundRect(p.x - 30, p.y - 8, p.x + 30, p.y + 8, 8f, 8f, shotPaint)
            }
            CharacterType.SHREK -> {
                // Bolas de lama verde oliva
                shotPaint.color = Color.parseColor("#7CB342")
                c.drawCircle(p.x, p.y, 20f, shotPaint)
            }
            CharacterType.HULK -> {
                // Punho/Onda Gama gigante verde
                shotPaint.color = Color.parseColor("#4CAF50")
                c.drawCircle(p.x, p.y, 35f, shotPaint)
            }
            CharacterType.SUPERMAN -> {
                // Visão de calor vermelha
                shotPaint.color = Color.RED
                shotPaint.strokeWidth = 10f
                c.drawLine(p.x - 40, p.y, p.x + 40, p.y, shotPaint)
            }
            else -> {
                // Clássico vômito ácido verde
                shotPaint.color = Color.parseColor("#4CAF50")
                c.drawCircle(p.x, p.y, 18f, shotPaint)
            }
        }
    }

    private fun drawStartScreen(c: Canvas) {
        splashBitmap?.let {
            c.drawBitmap(it, null, Rect(0, 0, screenWidth, screenHeight), null)
        } ?: c.drawColor(Color.BLACK)
        
        c.drawColor(Color.argb(135, 0, 0, 0))
        
        textPaint.textSize = 140f
        textPaint.color = Color.parseColor("#FF5722")
        c.drawText("VULTURE CHAOS", screenWidth / 2f, screenHeight / 2.7f, textPaint)
        
        textPaint.textSize = 138f
        textPaint.color = Color.WHITE
        c.drawText("VULTURE CHAOS", screenWidth / 2f - 4, screenHeight / 2.7f - 4, textPaint)

        textPaint.textSize = 55f
        val alpha = (sin(System.currentTimeMillis() / 200.0) * 127 + 128).toInt()
        textPaint.color = Color.argb(alpha, 255, 255, 255)
        c.drawText("TOQUE PARA ENTRAR NO CAOS", screenWidth / 2f, screenHeight / 2f + 150f, textPaint)
    }

    private fun drawCharacterSelection(c: Canvas) {
        c.drawColor(Color.argb(245, 12, 12, 22))
        textPaint.textSize = 80f
        textPaint.color = Color.WHITE
        c.drawText("SELECIONE O SEU URUBU", screenWidth / 2f, 130f, textPaint)
        
        // Desenhar grid com scroll simplificado ou setas de navegação
        // Vamos usar paginação baseada em toques nas setas para caber todas as 8 skins de forma elegante!
        val size = CharacterType.values().size
        val itemsPerPage = 4
        val page = selectedCharacter.ordinal / itemsPerPage
        val startIdx = page * itemsPerPage
        
        val itemW = 400f
        val itemH = 340f
        val startY = 220f
        
        for (i in 0 until itemsPerPage) {
            val charIdx = startIdx + i
            if (charIdx >= size) break
            val charType = CharacterType.values()[charIdx]
            
            // Layout de 2 colunas e 2 linhas
            val col = i % 2
            val row = i / 2
            val xCenter = if (col == 0) screenWidth / 3f else 2 * screenWidth / 3f
            val yCenter = startY + row * (itemH + 60f) + itemH / 2
            
            val r = RectF(xCenter - itemW/2, yCenter - itemH/2, xCenter + itemW/2, yCenter + itemH/2)
            val isSel = selectedCharacter == charType
            
            drawCharOption(c, r, charType.displayName, characterBitmaps[charType], isSel, charType.description)
        }
        
        // Indicador de Páginas
        textPaint.textSize = 40f
        textPaint.color = Color.parseColor("#B0BEC5")
        c.drawText("Página ${page + 1} de 2  (Toque em um Card para Escolher)", screenWidth/2f, screenHeight - 210f, textPaint)

        // Botão de confirmação
        val btnRect = RectF(screenWidth/2f - 250f, screenHeight - 160f, screenWidth/2f + 250f, screenHeight - 60f)
        uiPaint.color = Color.parseColor("#4CAF50")
        c.drawRoundRect(btnRect, 50f, 50f, uiPaint)
        
        textPaint.textSize = 45f
        textPaint.color = Color.WHITE
        c.drawText("CONFIRMAR SELEÇÃO", btnRect.centerX(), btnRect.centerY() + 15, textPaint)
    }

    private fun drawModeSelection(c: Canvas) {
        c.drawColor(Color.argb(240, 15, 15, 25))
        textPaint.textSize = 90f
        textPaint.color = Color.WHITE
        c.drawText("MODO DE JOGO", screenWidth / 2f, 180f, textPaint)

        val itemW = 500f; val cy = screenHeight / 2f
        val r1 = RectF(screenWidth/3f - itemW/2, cy-180, screenWidth/3f + itemW/2, cy+180)
        val r2 = RectF(2*screenWidth/3f - itemW/2, cy-180, 2*screenWidth/3f + itemW/2, cy+180)

        // Card Flappy
        uiPaint.style = Paint.Style.FILL
        uiPaint.color = Color.parseColor(if (selectedMode == GameMode.FLAPPY) "#006064" else "#212121")
        c.drawRoundRect(r1, 30f, 30f, uiPaint)
        uiPaint.style = Paint.Style.STROKE
        uiPaint.strokeWidth = 8f
        uiPaint.color = Color.parseColor(if (selectedMode == GameMode.FLAPPY) "#00E5FF" else "#757575")
        c.drawRoundRect(r1, 30f, 30f, uiPaint)
        
        textPaint.textSize = 65f
        textPaint.color = Color.WHITE
        c.drawText("FLAPPY", r1.centerX(), r1.centerY() - 30, textPaint)
        textPaint.textSize = 30f
        textPaint.color = Color.parseColor("#B0BEC5")
        c.drawText("Física padrão irritante,", r1.centerX(), r1.centerY() + 30, textPaint)
        c.drawText("desvie dos obstáculos.", r1.centerX(), r1.centerY() + 70, textPaint)

        // Card Chaos
        uiPaint.style = Paint.Style.FILL
        uiPaint.color = Color.parseColor(if (selectedMode == GameMode.CHAOS) "#4a0007" else "#212121")
        c.drawRoundRect(r2, 30f, 30f, uiPaint)
        uiPaint.style = Paint.Style.STROKE
        uiPaint.strokeWidth = 8f
        uiPaint.color = Color.parseColor(if (selectedMode == GameMode.CHAOS) "#FF1744" else "#757575")
        c.drawRoundRect(r2, 30f, 30f, uiPaint)
        
        textPaint.textSize = 65f
        textPaint.color = Color.WHITE
        c.drawText("CHAOS", r2.centerX(), r2.centerY() - 30, textPaint)
        textPaint.textSize = 30f
        textPaint.color = Color.parseColor("#B0BEC5")
        c.drawText("Voo livre total, vômito,", r2.centerX(), r2.centerY() + 30, textPaint)
        c.drawText("inimigos e chefões insanos.", r2.centerX(), r2.centerY() + 70, textPaint)

        val btnRect = RectF(screenWidth/2f - 200f, screenHeight - 180f, screenWidth/2f + 200f, screenHeight - 80f)
        uiPaint.style = Paint.Style.FILL
        uiPaint.color = Color.parseColor("#E65100")
        c.drawRoundRect(btnRect, 50f, 50f, uiPaint)
        
        textPaint.textSize = 45f
        textPaint.color = Color.WHITE
        c.drawText("DECOLAR", btnRect.centerX(), btnRect.centerY() + 15, textPaint)
    }

    private fun drawBird(c: Canvas) {
        c.save()
        
        // Principio clássico de Squash and Stretch na física
        var squashX = 1.0f
        var squashY = 1.0f
        if (!isDying && selectedMode == GameMode.FLAPPY) {
            // Squeeze baseado na velocidade
            val velFactor = (birdVelocity / 35f).coerceIn(-0.15f, 0.15f)
            squashY = 1.0f + velFactor
            squashX = 1.0f - velFactor
        }

        if (isDying) {
            c.rotate(deathAngle, birdX + birdSize / 2, birdY + birdSize / 2)
        } else if (selectedMode == GameMode.FLAPPY) {
            val angle = (birdVelocity * 1.8f).coerceIn(-35f, 40f)
            c.rotate(angle, birdX + birdSize / 2, birdY + birdSize / 2)
        }

        if (playerHitFrames > 0 && playerHitFrames % 2 == 0) {
            birdPaint.colorFilter = PorterDuffColorFilter(Color.RED, PorterDuff.Mode.SRC_ATOP)
        } else {
            birdPaint.colorFilter = null
        }

        val flyBmp = characterFlyBitmaps[selectedCharacter]
        val staticBmp = characterBitmaps[selectedCharacter]

        // Centralizar transformações para squash e stretch
        c.scale(squashX, squashY, birdX + birdSize / 2, birdY + birdSize / 2)

        // Se o personagem possuir um spritesheet de voo próprio
        if (flyBmp != null) {
            val fW = flyBmp.width / totalFrames
            val src = Rect(currentFrame * fW, 0, (currentFrame + 1) * fW, flyBmp.height)
            val destRect = RectF(birdX, birdY, birdX + birdSize, birdY + birdSize)
            if (playerAttackFrames > 0) destRect.offset(10f, -5f)
            c.drawBitmap(flyBmp, src, destRect, birdPaint)
        } else if (staticBmp != null) {
            // Se for estático (skins do Deadpool, Spider-man, Iron Man, Shrek, Hulk, Superman)
            // Desenhar asas batendo programaticamente atrás do corpo para dar movimento fluido!
            drawProgrammaticWings(c, birdX, birdY)
            
            val destRect = RectF(birdX, birdY, birdX + birdSize, birdY + birdSize)
            if (playerAttackFrames > 0) destRect.offset(10f, -5f)
            c.drawBitmap(staticBmp, null, destRect, birdPaint)
        }

        c.restore()
        birdPaint.colorFilter = null
    }

    private fun drawProgrammaticWings(c: Canvas, bx: Float, by: Float) {
        c.save()
        // Posição de encaixe da asa
        val wingX = bx + birdSize * 0.35f
        val wingY = by + birdSize * 0.55f
        
        // Ângulo de oscilação oscila suavemente com o tempo
        val wingAngle = sin(System.currentTimeMillis() * 0.02) * 40f
        c.rotate(wingAngle, wingX, wingY)
        
        // Desenhar uma asa escura estilizada em formato cartoon
        uiPaint.shader = null
        uiPaint.style = Paint.Style.FILL
        uiPaint.color = when (selectedCharacter) {
            CharacterType.IRONMAN -> Color.parseColor("#B71C1C") // Asas vermelhas metálicas
            CharacterType.SHREK -> Color.parseColor("#558B2F") // Asas verdes
            CharacterType.HULK -> Color.parseColor("#4A148C") // Asas roxas do short rasgado
            CharacterType.SUPERMAN -> Color.parseColor("#D50000") // Capa vermelha de asas
            CharacterType.DEADPOOL -> Color.parseColor("#212121") // Asas pretas táticas
            else -> Color.parseColor("#1C1C1C")
        }
        
        // Desenhar a asa usando oval estilizado
        val wingRect = RectF(wingX - 100f, wingY - 30f, wingX + 15f, wingY + 30f)
        c.drawOval(wingRect, uiPaint)
        
        // Detalhe da asa de ferro/teia
        if (selectedCharacter == CharacterType.SPIDERMAN) {
            uiPaint.style = Paint.Style.STROKE
            uiPaint.color = Color.BLACK
            uiPaint.strokeWidth = 3f
            c.drawOval(wingRect, uiPaint)
            c.drawLine(wingX - 100f, wingY, wingX + 15f, wingY, uiPaint)
        }
        
        c.restore()
    }

    private fun drawCharOption(c: Canvas, r: RectF, name: String, b: Bitmap?, sel: Boolean, desc: String) {
        uiPaint.style = Paint.Style.FILL
        uiPaint.color = Color.parseColor(if (sel) "#1B5E20" else "#212121")
        c.drawRoundRect(r, 25f, 25f, uiPaint)
        
        uiPaint.style = Paint.Style.STROKE
        uiPaint.strokeWidth = 6f
        uiPaint.color = Color.parseColor(if (sel) "#4CAF50" else "#616161")
        c.drawRoundRect(r, 25f, 25f, uiPaint)
        
        b?.let { 
            c.drawBitmap(it, null, RectF(r.left + 90f, r.top + 25f, r.right - 90f, r.bottom - 125f), null) 
        }
        
        textPaint.textSize = 34f
        textPaint.color = Color.WHITE
        c.drawText(name, r.centerX(), r.bottom - 75f, textPaint)
        
        textPaint.textSize = 21f
        textPaint.color = Color.parseColor("#B0BEC5")
        c.drawText(desc, r.centerX(), r.bottom - 30f, textPaint)
    }

    private fun drawGameOver(c: Canvas) {
        c.drawColor(Color.argb(195, 0, 0, 0))
        textPaint.textSize = 110f
        textPaint.color = Color.RED
        c.drawText("URUBU ABATIDO", screenWidth / 2f, screenHeight / 2.5f, textPaint)
        
        textPaint.textSize = 65f
        textPaint.color = Color.WHITE
        c.drawText("Pontuação Final: $score", screenWidth / 2f, screenHeight / 2f, textPaint)
        
        textPaint.textSize = 45f
        textPaint.color = Color.parseColor("#FFCC80")
        c.drawText("Toque na tela para voltar e tentar novamente", screenWidth / 2f, screenHeight / 2f + 140f, textPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        performClick()
        val x = event.x; val y = event.y
        if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
            when (gameState) {
                GameState.START -> gameState = GameState.CHARACTER_SELECTION
                GameState.CHARACTER_SELECTION -> {
                    val btnRect = RectF(screenWidth/2f - 250f, screenHeight - 160f, screenWidth/2f + 250f, screenHeight - 60f)
                    if (btnRect.contains(x, y)) {
                        gameState = GameState.MODE_SELECTION
                    } else {
                        // Descobrir qual Card foi clicado na paginação
                        val page = selectedCharacter.ordinal / 4
                        val startIdx = page * 4
                        val itemW = 400f
                        val itemH = 340f
                        val startY = 220f
                        
                        for (i in 0 until 4) {
                            val charIdx = startIdx + i
                            if (charIdx >= CharacterType.values().size) break
                            
                            val col = i % 2
                            val row = i / 2
                            val xCenter = if (col == 0) screenWidth / 3f else 2 * screenWidth / 3f
                            val yCenter = startY + row * (itemH + 60f) + itemH / 2
                            val r = RectF(xCenter - itemW/2, yCenter - itemH/2, xCenter + itemW/2, yCenter + itemH/2)
                            
                            if (r.contains(x, y)) {
                                selectedCharacter = CharacterType.values()[charIdx]
                                break
                            }
                        }
                        
                        // Toque fora dos cards mas nas laterais muda de página
                        if (y > startY && y < screenHeight - 200f && !btnRect.contains(x, y)) {
                            val curPage = selectedCharacter.ordinal / 4
                            if (x < screenWidth / 5f) {
                                // Voltar página
                                val newIdx = (curPage - 1).coerceIn(0, 1) * 4
                                selectedCharacter = CharacterType.values()[newIdx]
                            } else if (x > 4 * screenWidth / 5f) {
                                // Avançar página
                                val newIdx = (curPage + 1).coerceIn(0, 1) * 4
                                selectedCharacter = CharacterType.values()[newIdx]
                            }
                        }
                    }
                }
                GameState.MODE_SELECTION -> {
                    val btnRect = RectF(screenWidth/2f - 200f, screenHeight - 180f, screenWidth/2f + 200f, screenHeight - 80f)
                    if (btnRect.contains(x, y)) {
                        resetGame()
                        gameState = GameState.PLAYING
                    } else {
                        if (x < screenWidth / 2f) selectedMode = GameMode.FLAPPY
                        else selectedMode = GameMode.CHAOS
                    }
                }
                GameState.PLAYING -> {
                    if (isDying) return true
                    if (selectedMode == GameMode.FLAPPY) {
                        if (event.action == MotionEvent.ACTION_DOWN) birdVelocity = jumpStrength
                    } else {
                        targetX = x - birdSize / 2
                        targetY = y - birdSize / 2
                    }
                }
                GameState.GAME_OVER -> gameState = GameState.START
            }
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    data class Pipe(var x: Float, val topHeight: Float, var passed: Boolean = false)
    data class Enemy(var x: Float, var y: Float, var hp: Int = 1)
    data class Projectile(var x: Float, var y: Float, val speed: Float, val isPlayer: Boolean, val charType: CharacterType)
    
    class Particle(var x: Float, var y: Float, val color: Int) {
        var vx = (Math.random() * 12 - 6).toFloat()
        var vy = (Math.random() * 12 - 6).toFloat()
        var size = (Math.random() * 10 + 6).toFloat()
        var life = 1.0f
        private val decay = (Math.random() * 0.04 + 0.02).toFloat()
        
        fun update() {
            x += vx
            y += vy
            vy += 0.2f
            life -= decay
            size *= 0.95f
        }
    }

    class Boss(var x: Float, var y: Float) {
        var hp = 100
        val size = 260f
        private var dy = 6f
        private var angle = 0f
        
        fun update(screenWidth: Int, screenHeight: Int) {
            x += ((screenWidth - size - 120f) - x) * 0.05f
            y += dy
            if (y < 120f || y > screenHeight - size - 180f) {
                dy = -dy
            }
            angle += 0.05f
        }
    }
    
    private val pipePaint = Paint().apply { style = Paint.Style.FILL }
}
