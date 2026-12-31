extends SceneTree


## İki hareketli mancınık ve arkalarından gelen okçu. Geçiş ile ilk atış arasında
## konum ışınlaması, geri adım ve sık yön değişimi olmamalı.
func _initialize():
	call_deferred("run")


func run():
	var g = load("res://main.tscn").instantiate()
	root.add_child(g)
	g.set_physics_process(false)
	g.forts[1].side = 1
	g.started = true
	g.spawn = 10.
	g.select_attack()
	for k in [4, 4, 2]:
		g.add_unit(1, k, 0, 0)
	var left = g.units[0]
	var right = g.units[1]
	var archer = g.units[2]
	left.pos = Vector2(204.7, 381.3)
	right.pos = Vector2(323.3, 339.9)
	archer.pos = Vector2(274.5, 428.)
	left.cool = 2.2
	right.cool = 2.03
	right.face = right.pos.direction_to(Vector2(270, 151))
	var old = archer.face
	var last_sign = 0.
	var turns = 0
	var blocked = 0
	var dt = 1. / 60.
	for j in 360:
		var oldpos = archer.pos
		g._physics_process(dt)
		assert(archer.pos.y <= oldpos.y + .0001)
		assert(oldpos.distance_to(archer.pos) <= g.SPEED[2] * dt + .001)
		for u in [left, right]:
			assert(u.pos.distance_to(archer.pos) >= 55. - .0002)
		if not archer.walk and archer.pos.y > max(left.pos.y, right.pos.y):
			blocked += 1
		var delta = old.angle_to(archer.face)
		if abs(delta) > .005:
			if delta * last_sign < 0.:
				turns += 1
			last_sign = sign(delta)
		old = archer.face
		if archer.action > 0:
			break
	print(
		"Archer ",
		archer.pos,
		" siege ",
		left.pos,
		"  ",
		right.pos,
		" actions ",
		archer.action,
		" turns ",
		turns,
		" stopped frames before passage ",
		blocked
	)
	assert(archer.pos.y < min(left.pos.y, right.pos.y))
	assert(archer.action >= 1)
	assert(turns <= 3 and blocked < 12)
	print("PASS - live bridge crossing and attack")
	for player in g.sound:
		player.stop()
	await create_timer(.4).timeout
	quit()
