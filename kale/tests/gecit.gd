extends SceneTree


## V6'da takılmanın görüldüğü köprü için örnek oyun durumu.
## Yalnızca maçın başlangıç durumunu kurar. Hareket, nişan ve vuruşlar oyun tarafından yönetilir.
func _initialize():
	call_deferred("setup")


func setup():
	var g = load("res://main.tscn").instantiate()
	root.add_child(g)
	g.started = true
	g.forts[1].side = 1
	g.forts[0].hp = 64
	g.select_attack()
	g.clock = 105.
	g.elapsed = 15.
	g.spawn = 4.8
	g.hints = 5
	g.rack = "LUUUBLT"
	g.played = ["KALEM", "ARKADAŞ", "KARTAL", "SAVAŞÇI", "REFAH"]
	g.add_unit(1, 4, 0, 0)
	g.add_unit(1, 4, 0, 0)
	g.add_unit(1, 2, 0, 0)
	var left = g.units[0]
	var right = g.units[1]
	var archer = g.units[2]
	left.pos = Vector2(204.7, 381.3)
	right.pos = Vector2(323.3, 339.9)
	left.cool = 2.2
	right.cool = 2.03
	right.face = right.pos.direction_to(Vector2(270, 151))
	archer.pos = Vector2(274.5, 428.)
	g.field.focus = 2.08
	g.field.zoom = 1.
	g.field.lean = .48
	g.field.sync(g, 1. / 60.)
