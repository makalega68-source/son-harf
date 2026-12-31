extends SceneTree
## V6'da aynı birim için kısa aralıkla iki farklı kaçınma yönü seçiliyordu.
## Bu test maç süresini ve kule hasarını devre dışı bırakıp yalnızca yolu sınar.
const DT = 1. / 60.
var g
var runs = 0
var max_turns = 0
var failed = false


func _initialize():
	call_deferred("run")


func expect(ok, message):
	if not ok:
		if not failed:
			push_error(message)
		failed = true


func prepare(side, k, p1, p2, p3):
	g.reset()
	g.forts[1].side = side
	var target = 0 if side == 1 else 2
	for which in [4, 4, k]:
		g.add_unit(side, which, 0, target)
	g.units[0].pos = p1
	g.units[1].pos = p2
	g.units[2].pos = p3
	return g.units[2]


func travel(a, centered = false):
	var prev = 0
	var turns = 0
	var direction = a.face
	var crossed = false
	for _n in 480:
		var old: Vector2 = a.pos
		g.advance(a, DT)
		if (
			(a.pos.y - g.units[0].pos.y) * a.side < 0.
			and (a.pos.y - g.units[1].pos.y) * a.side < 0.
		):
			crossed = true
		if a.walk:
			expect(a.face.dot(a.velocity.normalized()) > .999, "Hareket yönü ile bakış farklı")
			expect(old.distance_to(a.pos) < g.SPEED[a.k] * DT + .001, "Adım sınırı aşıldı")
		for j in 2:
			var b = g.units[j]
			expect(a.pos.distance_to(b.pos) >= g.RAD[a.k] + g.RAD[b.k] - .0002, "Üst üste binme")
		var da = direction.angle_to(a.face)
		if abs(da) > .005:
			if prev * da < 0:
				turns += 1
			prev = sign(da)
		direction = a.face
		if a.action > 0:
			break
		if centered:
			expect(a.walk, "Düz, açık yolda bekleme")
	max_turns = maxi(max_turns, turns)
	expect(turns < 5, "Sık yön değiştirme")
	expect(a.action > 0 and crossed, "Geçit tamamlanamadı")
	if centered:
		expect(turns == 0, "Düz, açık yolda yön değişimi")
	runs += 1


func blocked():
	var a = prepare(1, 2, Vector2(225, 340), Vector2(315, 340), Vector2(270, 428))
	var p = a.pos
	var f = a.face
	for j in 120:
		g.advance(a, DT)
		expect(
			a.pos == p and a.face == f and not a.walk and a.stride == 0., "Kapalı geçitte hareket"
		)
	g.units[0].pos.x = 201
	g.units[1].pos.x = 339
	for j in 22:
		g.advance(a, DT)
		if a.walk:
			break
	expect(a.walk, "Yol açıldığında hareket başlamadı")
	travel(a, true)


func run():
	g = load("res://main.tscn").instantiate()
	root.add_child(g)
	g.set_physics_process(false)
	travel(prepare(1, 2, Vector2(204.7, 381.3), Vector2(323.3, 339.9), Vector2(274.5, 408.6)))
	travel(prepare(1, 2, Vector2(204.8, 340.2), Vector2(323.3, 339.9), Vector2(269.5, 392.3)))
	for side in [-1, 1]:
		for k in [0, 1, 2, 3]:
			for gap in [120., 124., 130., 136., 140.]:
				for off in [-4., 0., 5.]:
					for sx in [202., 248., 270., 282., 338.]:
						var y = 357. if side == 1 else 350.
						travel(
							prepare(
								side,
								k,
								Vector2(270. - gap * .5 + off, y),
								Vector2(270. + gap * .5 + off, y),
								Vector2(sx, 486. if side == 1 else 211.)
							)
						)
	for spacing in [130., 120., 116., 112.]:
		travel(
			prepare(
				1,
				2,
				Vector2(270 - spacing * .5, 336),
				Vector2(270 + spacing * .5, 336),
				Vector2(270., 460.)
			),
			true
		)
	blocked()
	for player in g.sound:
		player.stop()
	await create_timer(.35).timeout
	print("FAIL" if failed else "PASS", " runs=", runs, " max_turn_reversals=", max_turns)
	quit(1 if failed else 0)
