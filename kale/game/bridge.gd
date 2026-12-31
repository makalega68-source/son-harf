extends RefCounted
## Birimler köprünün yerel koordinatlarında ilerler. Her plan aynı simülasyon
## adımında tamamlanır, bulunan yol o birime aittir. Arama ızgarası ortaktır.
const LEFT = 193.
const RIGHT = 347.
const TOP = 184.
const BOTTOM = 506.
const ORIGIN = Vector2(194., 184.)
const CELLS = Vector2i(39, 81)
const STEP = 4.
const EPS = 0.001
const RAD = [23, 24, 24, 28, 31]
var grid = AStarGrid2D.new()
var obstacles: Array[Vector2] = []
var widths: Array[float] = []


func _init():
	grid.region = Rect2i(Vector2i.ZERO, CELLS)
	grid.offset = ORIGIN
	grid.cell_size = Vector2.ONE * STEP
	grid.diagonal_mode = AStarGrid2D.DIAGONAL_MODE_ONLY_IF_NO_OBSTACLES
	grid.default_compute_heuristic = AStarGrid2D.HEURISTIC_OCTILE
	grid.default_estimate_heuristic = AStarGrid2D.HEURISTIC_OCTILE
	grid.update()


static func inside(p: Vector2) -> bool:
	return p.x >= LEFT and p.x <= RIGHT and p.y >= TOP and p.y <= BOTTOM


# Aynı karede daha önce hareket etmiş askerlerin de konumunu kullan.
# Sadece adımın sonunu değil, geçtiği parçanın tamamını denetle.
static func open_step(a, to: Vector2, group: Array) -> bool:
	if not inside(to):
		return false
	var start: Vector2 = a.pos
	var diff = to - start
	var length2 = diff.length_squared()
	for b in group:
		if b.uid == a.uid or not b.alive:
			continue
		var delta: Vector2 = b.pos - start
		var r: float = RAD[a.k] + RAD[b.k]
		var d = clampf(delta.dot(diff) / maxf(.0000001, length2), 0., 1.)
		if (delta - d * diff).length_squared() < r * r - EPS:
			return false
	return true


func _clear(start: Vector2, goal: Vector2) -> bool:
	var line = goal - start
	var q = maxf(line.length_squared(), .00001)
	for j in obstacles.size():
		var delta = obstacles[j] - start
		var ratio = clampf(delta.dot(line) / q, 0., 1.)
		if (delta - line * ratio).length_squared() < widths[j] * widths[j] - EPS:
			return false
	return true


func _cell(p: Vector2) -> Vector2i:
	return Vector2i(((p - ORIGIN) / STEP).round()).clamp(Vector2i.ZERO, CELLS - Vector2i.ONE)


func _space():
	grid.fill_solid_region(grid.region, false)
	for j in obstacles.size():
		var p = (obstacles[j] - ORIGIN) / STEP
		var r = widths[j] / STEP
		for y in range(maxi(0, ceili(p.y - r)), mini(CELLS.y, floori(p.y + r) + 1)):
			var dx = sqrt(maxf(0., r * r - (y - p.y) * (y - p.y)))
			var x0 = maxi(0, ceili(p.x - dx))
			var x1 = mini(CELLS.x - 1, floori(p.x + dx))
			if x0 <= x1:
				grid.fill_solid_region(Rect2i(x0, y, x1 - x0 + 1, 1), true)


func _anchor(p: Vector2):
	var center = _cell(p)
	if not grid.is_point_solid(center) and _clear(p, grid.get_point_position(center)):
		return center
	var closest = null
	var best = INF
	for dx in range(-2, 3):
		for dy in range(-2, 3):
			var c = center + Vector2i(dx, dy)
			if not grid.is_in_boundsv(c) or grid.is_point_solid(c):
				continue
			var at = grid.get_point_position(c)
			var cost = p.distance_squared_to(at)
			if cost < best and _clear(p, at):
				best = cost
				closest = c
	return closest


func _simplify(start: Vector2, route: PackedVector2Array) -> PackedVector2Array:
	var out = PackedVector2Array()
	var next = 0
	while next < route.size():
		var j = route.size() - 1
		while j >= next and not _clear(start, route[j]):
			j -= 1
		if j < next:
			return PackedVector2Array()
		if start.distance_squared_to(route[j]) > .0001:
			out.append(route[j])
		start = route[j]
		next = j + 1
	return out


func plan(a, group: Array, dst: Vector2, reach: float, base: int) -> PackedVector2Array:
	obstacles.clear()
	widths.clear()
	var here: Vector2 = a.pos
	for b in group:
		if not b.alive or a.uid == b.uid:
			continue
		obstacles.append(b.pos)
		widths.append(float(RAD[a.k] + RAD[b.k]))
	# Yol açıksa yakın komşular ilave bir kaçınma kuvveti uygulamaz.
	# Kuşatma araçları menzile girince iki kanatta kalır.
	var goals: Array[Vector2] = []
	var radius = reach - .16
	var exact = dst + dst.direction_to(here) * radius
	# Yan şeritteki mancınık atışa hazırlanırken köprü ortasına kırmasın.
	# Kalkan ya da okçu kanadı tutuyorsa dış kenarı da dene.
	if a.k == 4 and a.lane != 0 and base in [-1, 0, 2]:
		var side = signf(a.lane)
		for x in [270. + side * 70., 270. + side * 76., 270. + side * 64.]:
			var dt = x - dst.x
			if absf(dt) >= radius:
				continue
			var side_goal = Vector2(x, dst.y + signf(here.y - dst.y) * sqrt(radius * radius - dt * dt))
			if inside(side_goal) and _clear(side_goal, side_goal):
				if _clear(here, side_goal):
					return PackedVector2Array([side_goal])
				goals.append(side_goal)
	var dx = here.x - dst.x
	if base in [0, 2] and absf(dx) < radius:
		var dy = sqrt(radius * radius - dx * dx)
		var straight = Vector2(here.x, dst.y + signf(here.y - dst.y) * dy)
		if inside(straight) and absf(here.y - dst.y) > dy:
			goals.append(straight)
	if inside(exact):
		goals.append(exact)
	for p in goals:
		if _clear(here, p):
			return PackedVector2Array([p])
	# Aynı menzil üzerinde ufak yatay düzeltmeler, dar bir geçitten çıkarken
	# geldiği yöne geri kırmak yerine tek hamlede atış noktasına varmayı sağlar.
	if base in [0, 2] and a.k != 4:
		for offset in [4., 8., 12., 16., 24., 32.]:
			for dir in [-1., 1.]:
				var x = here.x + dir * offset
				var margin = radius * radius - (x - dst.x) * (x - dst.x)
				if margin <= 0.:
					continue
				var landing = Vector2(x, dst.y + signf(here.y - dst.y) * sqrt(margin))
				if inside(landing) and _clear(here, landing):
					return PackedVector2Array([landing])
	# Menzil yayındaki boş noktaları da kontrol et. Tek bir işgal edilmiş
	# hedef noktası, yanındaki geçidi kilitlememeli.
	if base != -2:
		var ray = dst.direction_to(here)
		for j in range(1, 11):
			for sign_side in [-1., 1.]:
				var p = dst + ray.rotated(sign_side * j * .264) * radius
				if not inside(p) or not _clear(p, p):
					continue
				if _clear(here, p):
					return PackedVector2Array([p])
				goals.append(p)
	if goals.is_empty():
		return PackedVector2Array()
	_space()
	var start = _anchor(here)
	if start == null:
		return PackedVector2Array()
	var tried = {}
	for p in goals:
		if not _clear(p, p):
			continue
		var finish = _anchor(p)
		if finish == null or tried.has(finish):
			continue
		tried[finish] = true
		var route = grid.get_point_path(start, finish)
		# Aynı kapalı bölge için her karede yeniden arama yapılmaz.
		if route.is_empty():
			if tried.size() >= 4:
				break
			continue
		route.append(p)
		var result = _simplify(here, route)
		if not result.is_empty():
			return result
	return PackedVector2Array()
