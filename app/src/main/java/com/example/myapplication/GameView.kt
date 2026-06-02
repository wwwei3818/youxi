package com.example.myapplication

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.min
import kotlin.random.Random

class GameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0,
) : View(context, attrs, defStyle) {

    private val mapWidth = 21
    private val mapHeight = 15
    private val tilePadding = 2
    private var tileSize = 0
    private var offsetX = 0
    private var offsetY = 0

    private var dungeon: Dungeon = Dungeon(mapWidth, mapHeight).generate()
    private var player: Player = Player(0, 0)
    private var enemies = mutableListOf<Enemy>()
    private var items = mutableListOf<Item>()
    private var upgrades = 0
    private val vfx = mutableListOf<HitEffect>()
    private var stage = 1
    private var gameOver = false
    private var statusText = "探索随机地牢，战斗开始！"

    private val wallPaint = Paint().apply { color = Color.DKGRAY }
    private val floorPaint = Paint().apply { color = Color.rgb(220, 200, 170) }
    private val playerPaint = Paint().apply { color = Color.rgb(35, 120, 220) }
    private val enemyPaint = Paint().apply { color = Color.rgb(200, 40, 40) }
    private val tileBorderPaint = Paint().apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val textPaint = Paint().apply {
        color = Color.WHITE
        textSize = 42f
        isAntiAlias = true
    }
    private val smallTextPaint = Paint().apply {
        color = Color.LTGRAY
        textSize = 32f
        isAntiAlias = true
    }
    private val overlayPaint = Paint().apply { color = Color.argb(150, 20, 20, 20) }

    init {
        resetStage()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        tileSize = min(w / mapWidth, (h - 240) / mapHeight)
        offsetX = (w - tileSize * mapWidth) / 2
        offsetY = 60
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.BLACK)
        drawDungeon(canvas)
        drawEntities(canvas)
        drawStatus(canvas)
    }

    private fun drawDungeon(canvas: Canvas) {
        for (y in 0 until mapHeight) {
            for (x in 0 until mapWidth) {
                val left = offsetX + x * tileSize
                val top = offsetY + y * tileSize
                val right = left + tileSize
                val bottom = top + tileSize
                val paint = if (dungeon.tiles[y][x] == Tile.FLOOR) floorPaint else wallPaint
                canvas.drawRect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(), paint)
                canvas.drawRect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(), tileBorderPaint)
            }
        }
    }

    private fun drawEntities(canvas: Canvas) {
        enemies.forEach { enemy ->
            val left = offsetX + enemy.x * tileSize + tilePadding
            val top = offsetY + enemy.y * tileSize + tilePadding
            val right = left + tileSize - tilePadding * 2
            val bottom = top + tileSize - tilePadding * 2
            canvas.drawRect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(), enemyPaint)
            canvas.drawText("${enemy.hp}", left.toFloat() + 8, top.toFloat() + textPaint.textSize, smallTextPaint)
        }

        items.forEach { item ->
            val left = offsetX + item.x * tileSize + tilePadding
            val top = offsetY + item.y * tileSize + tilePadding
            val right = left + tileSize - tilePadding * 2
            val bottom = top + tileSize - tilePadding * 2
            val p = Paint().apply { color = if (item.type == ItemType.POTION) Color.MAGENTA else Color.YELLOW }
            canvas.drawCircle((left + right) / 2f, (top + bottom) / 2f, (tileSize - 8) / 2f, p)
        }

        val left = offsetX + player.x * tileSize + tilePadding
        val top = offsetY + player.y * tileSize + tilePadding
        val right = left + tileSize - tilePadding * 2
        val bottom = top + tileSize - tilePadding * 2
        canvas.drawRect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(), playerPaint)

        // draw VFX
        vfx.forEach { fx ->
            val cx = offsetX + fx.x * tileSize + tileSize / 2
            val cy = offsetY + fx.y * tileSize + tileSize / 2
            val alpha = ((fx.life / 8f) * 255).toInt().coerceIn(0, 255)
            val p = Paint().apply { color = Color.argb(alpha, 255, 200, 40); isAntiAlias = true }
            canvas.drawCircle(cx.toFloat(), cy.toFloat(), (tileSize * (fx.life / 8f)), p)
        }
    }

    private fun drawStatus(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), 54f, overlayPaint)
        canvas.drawText("第 $stage 层  HP: ${player.hp}  攻击: ${player.attack}", 20f, 42f, textPaint)
        canvas.drawText(statusText, 20f, height - 28f, smallTextPaint)
        if (gameOver) {
            canvas.drawRect(0f, height / 2f - 80f, width.toFloat(), height / 2f + 40f, overlayPaint)
            canvas.drawText("你已死亡，点击重启按钮开始新游戏", 16f, height / 2f - 20f, textPaint)
        }
    }

    fun movePlayer(dx: Int, dy: Int) {
        if (gameOver) {
            statusText = "游戏结束，请点击重试开始新一轮。"
            invalidate()
            return
        }

        val targetX = player.x + dx
        val targetY = player.y + dy
        if (!dungeon.isFloor(targetX, targetY)) {
            statusText = "前方是墙壁，无法移动。"
            invalidate()
            return
        }

        val enemy = enemies.firstOrNull { it.x == targetX && it.y == targetY }
        if (enemy != null) {
            attackEnemy(enemy)
        } else {
            player.x = targetX
            player.y = targetY
            checkItemPickup()
            statusText = "你向 ($targetX,$targetY) 移动。"
        }

        if (!gameOver) {
            if (enemies.isEmpty()) {
                stage++
                statusText = "清除本层敌人，进入第 $stage 层。"
                resetStage(keepStage = true)
            } else {
                enemyTurn()
            }
        }
        invalidate()
    }

    fun restartGame() {
        stage = 1
        gameOver = false
        player = Player(0, 0)
        statusText = "重置生命，重新进入随机地牢。"
        resetStage(keepStage = true)
        invalidate()
    }

    private fun attackEnemy(enemy: Enemy) {
        val dmg = player.attack + upgrades
        enemy.hp -= dmg
        statusText = "你攻击了敌人，造成 ${dmg} 点伤害。"
        vfx.add(HitEffect(enemy.x, enemy.y))
        if (enemy.hp <= 0) {
            enemies.remove(enemy)
            statusText = "敌人被击倒。剩余 ${enemies.size} 只。"
        }
    }

    private fun enemyTurn() {
        enemies.forEach { enemy ->
            if (enemy.isDead) return@forEach
            if (enemy.isAdjacent(player.x, player.y)) {
                player.hp -= enemy.attack
                statusText = "敌人反击，受到 ${enemy.attack} 点伤害。"
                vfx.add(HitEffect(player.x, player.y))
                if (player.hp <= 0) {
                    gameOver = true
                    statusText = "你已被击败。点击重启开始新游戏。"
                    return
                }
            } else {
                val (nx, ny) = enemy.nextMove(player.x, player.y, dungeon)
                if (dungeon.isFloor(nx, ny) && enemies.none { it.x == nx && it.y == ny } && !(player.x == nx && player.y == ny)) {
                    enemy.x = nx
                    enemy.y = ny
                }
            }
        }
        // update vfx lifetimes
        val iter = vfx.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            e.life -= 1
            if (e.life <= 0) iter.remove()
        }
    }

    private fun resetStage(keepStage: Boolean = false) {
        dungeon = Dungeon(mapWidth, mapHeight).generate()
        player = Player(0, 0)
        val spawn = dungeon.randomFloorPosition()
        player.x = spawn.first
        player.y = spawn.second
        spawnEnemies()
        gameOver = false
        if (!keepStage) stage = 1
    }

    private fun spawnEnemies() {
        enemies.clear()
        items.clear()
        val count = Random.nextInt(3, 6)
        repeat(count) {
            val (x, y) = dungeon.randomFloorPosition { px, py -> px != player.x || py != player.y }
            enemies.add(Enemy(x, y, hp = Random.nextInt(6, 10), attack = Random.nextInt(1, 4)))
        }
        spawnItems()
    }

    private fun spawnItems() {
        // spawn a few items including potions and chests
        val itemCount = Random.nextInt(3, 6)
        repeat(itemCount) {
            val (x, y) = dungeon.randomFloorPosition { px, py -> px != player.x || py != player.y }
            val t = if (Random.nextInt(100) < 60) ItemType.POTION else ItemType.CHEST
            items.add(Item(x, y, t))
        }
    }

    private fun checkItemPickup() {
        val picked = items.firstOrNull { it.x == player.x && it.y == player.y }
        if (picked != null) {
            when (picked.type) {
                ItemType.POTION -> {
                    player.hp = (player.hp + 8).coerceAtMost(20)
                    statusText = "捡到生命药水，恢复 8 点 HP。"
                }
                ItemType.CHEST -> {
                    // simple chest: gives random attack buff or hp
                    if (Random.nextBoolean()) {
                        player = player.copy(hp = (player.hp + 4).coerceAtMost(20))
                        statusText = "打开宝箱，获得 4 HP。"
                    } else {
                        statusText = "打开宝箱，发现武器，永久攻击 +1。"
                        // mutate attack: currently Player.attack is val, so use a simple upgrade map in this view
                        upgrades += 1
                    }
                }
            }
            items.remove(picked)
        }
    }

    private fun Dungeon.randomFloorPosition(block: (Int, Int) -> Boolean = { _, _ -> true }): Pair<Int, Int> {
        val candidates = mutableListOf<Pair<Int, Int>>()
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (tiles[y][x] == Tile.FLOOR && block(x, y)) {
                    candidates.add(Pair(x, y))
                }
            }
        }
        return if (candidates.isEmpty()) Pair(1, 1) else candidates.random()
    }
}

private class Dungeon(val width: Int, val height: Int) {
    val tiles = Array(height) { Array(width) { Tile.WALL } }

    fun generate(): Dungeon {
        // Simple room-based generator: place several rectangular rooms and connect their centers
        for (y in 0 until height) for (x in 0 until width) tiles[y][x] = Tile.WALL
        val rooms = mutableListOf<Rect>()
        val rnd = Random.Default
        val roomCount = rnd.nextInt(4, 8)

        repeat(roomCount) {
            val rw = rnd.nextInt(3, 7)
            val rh = rnd.nextInt(3, 6)
            val rx = rnd.nextInt(1, width - rw - 1)
            val ry = rnd.nextInt(1, height - rh - 1)
            val newRect = Rect(rx, ry, rw, rh)
            // simple overlap check
            if (rooms.any { it.intersects(newRect) }) return@repeat
            rooms.add(newRect)
            for (yy in ry until ry + rh) for (xx in rx until rx + rw) tiles[yy][xx] = Tile.FLOOR
        }

        // connect rooms via corridors (connect center to previous)
        for (i in 1 until rooms.size) {
            val a = rooms[i - 1].center()
            val b = rooms[i].center()
            // horizontal then vertical
            val (ax, ay) = a
            val (bx, by) = b
            if (rnd.nextBoolean()) {
                for (x in minOf(ax, bx)..maxOf(ax, bx)) tiles[ay][x] = Tile.FLOOR
                for (y in minOf(ay, by)..maxOf(ay, by)) tiles[y][bx] = Tile.FLOOR
            } else {
                for (y in minOf(ay, by)..maxOf(ay, by)) tiles[y][ax] = Tile.FLOOR
                for (x in minOf(ax, bx)..maxOf(ax, bx)) tiles[by][x] = Tile.FLOOR
            }
        }

        // small chance to open random floors
        repeat((width * height) / 40) {
            val x = rnd.nextInt(1, width - 1)
            val y = rnd.nextInt(1, height - 1)
            tiles[y][x] = Tile.FLOOR
        }

        return this
    }

    fun isFloor(x: Int, y: Int): Boolean {
        if (x < 0 || y < 0 || x >= width || y >= height) return false
        return tiles[y][x] == Tile.FLOOR
    }
}

private enum class Tile {
    WALL,
    FLOOR,
}

private data class Rect(val x: Int, val y: Int, val w: Int, val h: Int) {
    fun intersects(o: Rect): Boolean {
        return x < o.x + o.w && x + w > o.x && y < o.y + o.h && y + h > o.y
    }

    fun center(): Pair<Int, Int> = Pair(x + w / 2, y + h / 2)
}

private data class Player(var x: Int, var y: Int, var hp: Int = 20, val attack: Int = 4)

private data class Enemy(var x: Int, var y: Int, var hp: Int, val attack: Int) {
    val isDead: Boolean get() = hp <= 0

    fun isAdjacent(px: Int, py: Int): Boolean {
        return kotlin.math.abs(px - x) + kotlin.math.abs(py - y) == 1
    }

    fun nextMove(px: Int, py: Int, dungeon: Dungeon): Pair<Int, Int> {
        val dx = px - x
        val dy = py - y
        val options = mutableListOf<Pair<Int, Int>>()
        if (dx != 0) options.add(Pair(x + dx.coerceIn(-1, 1), y))
        if (dy != 0) options.add(Pair(x, y + dy.coerceIn(-1, 1)))
        options.shuffle()
        return options.firstOrNull { dungeon.isFloor(it.first, it.second) } ?: Pair(x, y)
    }
}
