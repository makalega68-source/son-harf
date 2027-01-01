extends Node2D
const ICON = preload("res://icons.webp")
const ARMY = preload("res://army.webp")
var victory_delay = 0.0
const B = Color("45d9ff")
const R = Color("ff6b54")
const G = Color("ffd174")
const INK = Color("091827")
const W = Color("fff5de")
var U = ["Piyade", "Kalkanlı", "Okçu", "Süvari", "Mancınık"]
const SPEED = [66, 45, 52, 102, 35]
const REACH = [34, 34, 137, 45, 174]
const HP = [49, 100, 38, 75, 64]
const HIT = [14, 11, 19, 26, 34]
var NAME = ["Rakip", "Köprü", "Sen"]
const P = [Vector2(270, 174), Vector2(119, 386), Vector2(270, 610)]
var lex: Dictionary
var racks: Array
var rack = ""
var chosen = []
var played = []
var forts = []
var waiting = []
var units = []
var shots = []
var stars = []
var pop = []
var clock = 120.0
var elapsed = 0.0
var t = 0.0
var spawn = 4.5
var enemy = 0
var command = 0
var goal = 1
var started = false
var frozen = false
var end = ""
var cue = ""
var note_time = 0.0
var hints = 0
var demo = false
var sound = []
# Alternate identical events between two independent emitters, so a second hit
# does not change the pitch or direction of a sample still ringing out.
const CUE_GAP := [0.030, 0.095, 0.230, 0.23, 0.105, 0.105, 0.235, 0.093]
const CUE_DB := [-4.0, -3.2, -4.0, -2.4, -5.5, -5.5, -4.4, -5.3]
const CUE_RATE := [1.0, 0.969, 1.038, 0.987, 1.017]
var cue_last := [-2.,-2.,-2.,-2.,-2.,-2.,-2.,-2.]
var cue_step := [0,0,0,0,0,0,0,0]
var cue_mask_until := -1.0
var field = preload("res://world.gd").new()
var height = 960.
var pad = 0.
var base_x = 0.
var top_inset = 0.
var bottom_safe = 0.
var trace_controls = false


func layout():
	var view = get_viewport_rect().size * .5
	height = maxf(960., view.y)
	# Keep the primary control clear of Android's transient three-button strip.
	bottom_safe = minf(43., height - 960.) if OS.has_feature("android") else 0.
	pad = height - 960. - bottom_safe
	top_inset = minf(pad * .29, 38.)
	base_x = (view.x - 540.) * .5
	scale = Vector2(2, 2)
	position = Vector2(base_x * 2, 0)


var english = false
var opening = "KALEM"


func loc(tr_text, en_text):
	return en_text if english else tr_text


func _ready():
	trace_controls = "--trace-controls" in OS.get_cmdline_user_args()
	english = "--english" in OS.get_cmdline_user_args()
	if english:
		U = ["Infantry", "Guard", "Archer", "Rider", "Catapult"]
		NAME = ["Rival", "Bridge", "You"]
		opening = "STONE"
	if "--quiet-fx" in OS.get_cmdline_user_args():
		AudioServer.set_bus_mute(0, true)
	get_tree().quit_on_go_back = false
	layout()
	init_fx()
	get_viewport().size_changed.connect(layout)
	if "--film" in OS.get_cmdline_user_args():
		seed(406)
	add_child(field)
	lex = JSON.parse_string(FileAccess.get_file_as_string(loc("res://words.txt", "res://words_en.txt")))
	racks = lex.keys()
	demo = "--film" in OS.get_cmdline_user_args()
	for idx in 16:
		var player = AudioStreamPlayer2D.new()
		player.stream = load("res://%d.wav" % (idx % 8))
		player.max_distance = 2700.0
		player.attenuation = 1.0
		player.panning_strength = 0.64
		player.max_polyphony = 1
		add_child(player)
		sound.append(player)
	reset()
	field.sync(self, 0.016)
	if OS.has_feature("android"):
		print("MEYDAN_READY")
	if OS.is_debug_build() and "--check" in OS.get_cmdline_user_args():
		checks()


func silence_field():
	for emitter in sound:
		emitter.stop()
	cue_mask_until = -1.
	cue_last.fill(-2.)


func play_field_cue(idx: int, x: float = 270., gain_db: float = 0.):
	if frozen or sound.size() < 16 or AudioServer.is_bus_mute(0):
		return
	if t - cue_last[idx] < CUE_GAP[idx]:
		return
	cue_last[idx] = t
	var step: int = cue_step[idx]
	cue_step[idx] = (step + 1) % 10
	var emitter: AudioStreamPlayer2D = sound[idx + 8 * (step % 2)]
	var crowd := 0
	for other in sound:
		if other.playing:
			crowd += 1
	if idx == 2 or idx == 6:
		cue_mask_until = t + .20
	var overlap := -minf(6., maxf(0., float(crowd - 1)) * 1.65)
	if idx in [4,5,7] and t < cue_mask_until:
		overlap -= 4.0
	emitter.position = Vector2(270.0 + clampf(x - 270., -220., 220.) * .69, get_viewport_rect().size.y * .5)
	emitter.volume_db = CUE_DB[idx] + gain_db + overlap
	emitter.pitch_scale = CUE_RATE[step % 5]
	emitter.play()


func reset():
	silence_field()
	serial = 0
	victory_delay = 0
	forts = [
		{"side": -1, "hp": 150, "max": 150},
		{"side": 0, "hp": 35, "max": 65},
		{"side": 1, "hp": 150, "max": 150}
	]
	waiting.clear()
	units.clear()
	shots.clear()
	pop.clear()
	stars.clear()
	explosions.clear()
	played.clear()
	rack = racks.front()
	chosen.clear()
	clock = 120
	elapsed = 0
	enemy = 0
	spawn = 5.0
	command = 0
	goal = 1
	started = false
	frozen = false
	end = ""
	cue = ""
	note_time = 0
	hints = 0


func word():
	var w = ""
	for i in chosen:
		w += rack[i]
	return w


func tell(s):
	cue = s
	note_time = 1.9


const Bridge = preload("res://bridge.gd")
const RAD = Bridge.RAD
var bridge = Bridge.new()
var serial = 0


# Koridor seçimi ve hareket mesafeleri oyun koordinatlarında hesaplanır.
func deploy(team, k, order, target):
	for lane in [-68, 68, 0] if k == 4 else ([68, 0, -68] if k == 3 else [0, -68, 68]):
		var pos = Vector2(270 + lane, 486 if team == 1 else 211)
		var free = true
		for b in units:
			if pos.distance_to(b.pos) < RAD[k] + RAD[b.k] + 3:
				free = false
		if not free:
			continue
		serial += 1
		units.append(
			{
				"uid": serial,
				"lock": 0,
				"path": PackedVector2Array(),
				"nav_target": pos,
				"retry": 0.,
				"lead": Vector2.ZERO,
				"side": team,
				"stride": 0.0,
				"k": k,
				"pos": pos,
				"lane": lane,
				"hp": HP[k],
				"cool": 0.0,
				"step": 0.0,
				"swing": 0.0,
				"face": Vector2(0, -team),
				"target": target,
				"order": order,
				"hurt": 0.0,
				"alive": true,
				"walk": false,
				"action": 0,
				"velocity": Vector2.ZERO,
				"speed": 0.0
			}
		)
		burst(pos, B if team == 1 else R, 7)
		return true
	return false


func add_unit(team, k, order, target):
	if not deploy(team, k, order, target):
		waiting.append([team, k, order, target])


func advance(a, dt):
	a.cool -= dt
	a.swing = maxf(0., a.swing - dt)
	a.hurt = maxf(0., a.hurt - dt)
	a.retry = maxf(0., a.retry - dt)
	var i: int = a.target
	if a.order == 0 and forts[i].side == a.side:
		i = 0 if a.side == 1 else 2
		a.target = i
	var dst: Vector2 = [Vector2(270, 151), Vector2(119, 350), Vector2(270, 554)][i]
	var base = i
	var other = null
	var near = 210. if a.k == 4 else 166.
	for b in units:
		if b.side == a.side or not b.alive:
			continue
		var d = a.pos.distance_to(b.pos)
		if d > near + 12. or (d >= near and a.lock != b.uid):
			continue
		var cost = d - (12. if a.lock == b.uid else 0.)
		if cost < near:
			near = cost
			other = b
	var reach: float = REACH[a.k]
	if other != null:
		dst = other.pos
		base = -1
		reach = maxf(reach, RAD[a.k] + RAD[other.k] + 5.)
	elif a.order == 1 and forts[i].side == a.side:
		dst = Vector2(270 + a.lane, 399 if i == 1 else 461)
		base = -2
		reach = 3.
	else:
		reach += 34. if i == 1 else 26.
		if i == 1:
			reach = maxf(reach, 86.)
	var key: int = other.uid if other != null else -10 - base
	if a.lock != key:
		a.lock = key
		a.path = PackedVector2Array()
		a.retry = 0.
		a.lead = Vector2.ZERO
	var before: Vector2 = a.pos
	var gap = before.distance_to(dst)
	var want = gap > reach + .25
	var heading: Vector2 = a.face
	var limit = 0.
	if a.swing <= 0.:
		if want:
			# Sabit yol noktası, komşuların her karede sağ-sol kararı vermesini engeller.
			var path: PackedVector2Array = a.path
			if path.size() > 0 and dst.distance_squared_to(a.nav_target) > 22. * 22.:
				path.clear()
			if path.size() > 0 and before.distance_squared_to(path[0]) <= .04:
				path.remove_at(0)
			if path.is_empty() and a.retry <= 0.:
				path = bridge.plan(a, units, dst, reach, base)
				a.path = path
				a.nav_target = dst
				if path.is_empty():
					a.retry = .20 + .017 * (a.uid % 4)
			if not path.is_empty():
				var next: Vector2 = path[0]
				heading = before.direction_to(next)
				limit = before.distance_to(next)
				var probe = before + heading * minf(limit, 4.)
				if not Bridge.open_step(a, probe, units):
					path.clear()
					a.retry = .137 + .013 * (a.uid % 3)
					limit = 0.
					heading = a.face
		else:
			a.path.clear()
			a.retry = 0.
			if base == -2:
				heading = Vector2(0., -a.side)
			else:
				var lead = Vector2.ZERO
				if other != null and a.k in [2, 4]:
					lead = other.velocity * (1.27 if a.k == 4 else .75)
				a.lead = a.lead.lerp(lead, 1. - exp(-dt * 12.))
				heading = before.direction_to(dst + a.lead)
		if heading.length_squared() > .5:
			var turn = dt * (2.5 if a.k == 4 else 5.9)
			var angle = a.face.angle_to(heading)
			if absf(angle) <= turn:
				a.face = heading
			else:
				a.face = a.face.rotated(signf(angle) * turn).normalized()
	var aligned = a.face.dot(heading) > .9997
	var move = limit > 0. and aligned
	var speed: float = SPEED[a.k]
	a.speed = move_toward(a.speed, speed if move else 0., dt * speed * 6.)
	if move:
		var next = before + heading * minf(limit, a.speed * dt)
		if Bridge.open_step(a, next, units):
			a.pos = next
		else:
			a.path.clear()
			a.retry = .19
			a.speed = 0.
	elif not want and base != -2 and aligned and a.cool <= 0. and a.swing <= 0.:
		strike(a, other, base)
	a.velocity = (a.pos - before) / dt
	a.walk = a.velocity.length_squared() > .01
	a.step += before.distance_to(a.pos)
	a.stride = move_toward(a.stride, minf(1., a.velocity.length() / speed), dt * 7.)


func submit():
	var w = word()
	if w.length() < 3 or not lex[racks[hints % racks.size()]].has(w):
		tell(loc("Geçerli bir kelime kur", "Build a valid word"))
		return
	if (
		(
			units.filter(func(a): return a.side == 1).size()
			+ waiting.filter(func(u): return u[0] == 1).size()
		)
		>= 7
	):
		tell(loc("Birlik sınırı 7", "Limit of 7 units"))
		return
	if command == 2 and forts[goal].hp >= forts[goal].max:
		tell(loc("Bu kale sağlam", "This castle has full health"))
		return
	started = true
	if OS.has_feature("android"):
		print("MEYDAN_COMMAND")
	var k = w.length() - 3
	if command == 2:
		var power = min(10 * w.length(), forts[goal].max - forts[goal].hp)
		forts[goal].hp += power
		burst(P[goal], B, 14)
		label(P[goal], "+%d" % power, B)
		tell(NAME[goal] + loc(" onarıldı", " repaired"))
		play_field_cue(3)
	else:
		add_unit(1, k, command, goal)
		tell(w + "  •  " + U[k] + (loc(" savunmada", " defending") if command == 1 else loc(" yolda", " deployed")))
		play_field_cue(1)
	played.append(w)
	hints += 1
	rack = racks[hints % racks.size()]
	if hints % racks.size() != 0:
		rack = shuffle_letters(rack)
	chosen.clear()
	if command == 2:
		select_attack()


func shuffle_letters(s):
	var a = Array(s.split(""))
	a.shuffle()
	return "".join(a)


func select_attack():
	command = 0
	goal = 0 if forts[1].side == 1 else 1


func suggest():
	var list = lex[racks[hints % racks.size()]]
	var best = opening if hints == 0 else list.back()
	chosen.clear()
	for ch in best:
		for i in 7:
			if rack[i] == ch and not chosen.has(i):
				chosen.append(i)
				break
	note_time = 0


func tap(p):
	if p.x < 0 or p.x > 540:
		return
	if frozen or end != "":
		p.y -= pad * .5
		if end != "" and victory_delay > 0:
			return
		if Rect2(114, 491, 312, 77).has_point(p):
			if frozen:
				frozen = false
			else:
				reset()
		elif Rect2(114, 576, 312, 66).has_point(p):
			get_tree().quit()
		return
	if p.y < 61 + top_inset and p.x > 463:
		frozen = true
		silence_field()
		return
	note_time = 0
	if p.y < 642 + pad:
		for i in 3:
			if (
				Rect2(11 + 173 * i, 60 + top_inset, 172, 58).has_point(p)
				or (
					i == 0
					and (
						(p + Vector2(base_x, 0)).distance_to(field.project(Vector3(0., 2.15, -18.8)))
						< 49
					)
				)
				or (
					i == 1
					and (
						(p + Vector2(base_x, 0)).distance_to(
							field.project(Vector3(-1.68, 2.15, -10.55))
						)
						< 42
					)
				)
			):
				goal = i
				command = 1 if forts[i].side == 1 else 0
				tell(NAME[i] + (loc(" savunulacak", " selected for defense") if command else loc(" hedefte", " targeted")))
				return
		return
	p.y -= pad
	if p.y < 713:
		command = clampi(int((p.x - 21) / 166.), 0, 2)
		if command == 0:
			select_attack()
		elif command == 1:
			goal = 1 if forts[1].side == 1 else 2
		else:
			goal = 1 if forts[1].side == 1 and forts[1].hp < forts[1].max else 2
			if forts[goal].hp >= forts[goal].max:
				tell(loc("Hasarlı kalen yok", "Nothing to repair"))
				select_attack()
	elif p.y < 788:
		if p.x < 95:
			suggest()
		elif p.x > 444:
			chosen.clear()
		else:
			var index = floori((p.x - (270 - chosen.size() * 24)) / 48)
			if index >= 0 and index < chosen.size():
				chosen.remove_at(index)
	elif p.y < 878:
		var idx = clampi(int((p.x - 18) / 72), 0, 6)
		if idx in chosen:
			chosen.erase(idx)
		else:
			chosen.append(idx)
		play_field_cue(0, p.x)
	else:
		if p.x < 100:
			if not chosen.is_empty():
				chosen.pop_back()
		else:
			submit()


func _notification(what):
	if what == NOTIFICATION_WM_GO_BACK_REQUEST:
		if frozen or not started or end != "":
			get_tree().quit()
		else:
			frozen = true
			silence_field()
			queue_redraw()
		return
	if what == NOTIFICATION_APPLICATION_PAUSED:
		silence_field()
	if what == NOTIFICATION_APPLICATION_PAUSED and started and end == "":
		frozen = true
		queue_redraw()


func _input(e):
	# Native touch for Android and primary clicks for a physical mouse.
	# Mouse-from-touch emulation is disabled in the project to avoid double toggles.
	if e is InputEventScreenTouch:
		if not e.pressed or e.canceled:
			return
	elif e is InputEventMouseButton:
		if not e.pressed or e.button_index != MOUSE_BUTTON_LEFT or e.device == InputEvent.DEVICE_ID_EMULATION:
			return
	else:
		return
	tap(to_local(e.position))
	if trace_controls:
		print("MEYDAN_TOUCH ", e.get_class(), " selected=", chosen.size())
	queue_redraw()


func label(pos, s, c):
	pop.append(
		{"p": pos, "id": 1 if pos.x < 220 else (0 if pos.y < 350 else 2), "s": s, "c": c, "life": 1.0}
	)


func burst(pos, c, n):
	for i in n:
		stars.append(
			{
				"p": pos,
				"v": Vector2(randf_range(-70, 70), randf_range(-120, -15)),
				"life": randf_range(0.22, 0.65),
				"c": c
			}
		)


func strike(a, b, base):
	var k = a.k
	var damage = HIT[k]
	if k == 4:
		damage = 60 if base >= 0 else 15
	a.cool = [0.84, 1.05, 1.18, 0.92, 2.2][k]
	a.swing = 0.6 if k == 4 else 0.46
	a.action += 1
	var from = a.pos + a.face * (19 if k == 4 else 22)
	var dst = [Vector2(270, 151), Vector2(119, 350), Vector2(270, 554)][base] if base >= 0 else b.pos
	var delay = 0.29 if k != 4 else 0.47
	var dur = 0.46 if k == 2 else (0.8 if k == 4 else 0.04)
	if base < 0 and k in [2, 4]:
		dst += b.velocity * (dur + delay)
	shots.append(
		{
			"a": a,
			"b": b,
			"base": base,
			"from": from,
			"dst": dst,
			"age": -delay,
			"dur": dur,
			"damage": damage,
			"side": a.side,
			"k": k
		}
	)


func impact(o):
	detonate(o)
	var col = B if o.side == 1 else R
	if o.base >= 0:
		var i = o.base
		var f = forts[i]
		if f.side == o.side:
			return
		f.hp = max(0, f.hp - o.damage)
		if f.hp == 0:
			if i == 1:
				f.side = o.side
				f.hp = f.max
				select_attack()
				tell(loc("Köprü sende! Rakip kaleye ilerle", "Bridge captured! Attack their keep") if o.side == 1 else loc("Köprü düştü! Geri al", "Bridge lost! Take it back"))
				label(P[i] - Vector2(0, 65), loc("FETİH", "CAPTURE"), col)
				burst(P[i], G, 26)
				play_field_cue(3)
			else:
				victory_delay = 1.25
				burst(P[i] - Vector2(0, 45), G, 50)
				end = loc("ZAFER", "VICTORY") if i == 0 else loc("YENİLGİ", "DEFEAT")
		else:
			label(P[i] + Vector2(65, -45), "−%d" % o.damage, col)
		play_field_cue(2 if o.k == 4 or end != "" else 7, o.dst.x)
	else:
		if not o.b.alive:
			return
		if o.k in [2, 4] and o.dst.distance_to(o.b.pos) > RAD[o.b.k] + (25 if o.k == 4 else 5):
			burst(o.dst, G, 4)
			return
		o.b.hp -= o.damage
		o.b.hurt = 0.18
		if o.b.hp <= 0:
			o.b.alive = false
			burst(o.b.pos, col, 10)
		play_field_cue(2 if o.k == 4 else (7 if o.k == 2 else 4), o.dst.x, -1.7 if o.side < 0 else 0.)
	burst(o.dst, G, 8)


func step_game(dt):
	elapsed += dt
	clock = maxf(0.0, 120 - elapsed)
	spawn -= dt
	if spawn <= 0:
		add_unit(-1, [0, 1, 2, 0, 3, 2, 4][enemy % 7], 0, 1)
		spawn = 6.5 if clock > 40 else 4.9
		enemy += 1
	for pending in waiting.duplicate():
		if deploy(pending[0], pending[1], pending[2], pending[3]):
			waiting.erase(pending)
	for a in units:
		advance(a, dt)
	units = units.filter(func(a): return a.alive)
	for o in shots.duplicate():
		var firing = o.age < 0.
		o.age += dt
		if firing and o.a.alive and o.age >= 0. and o.k in [2, 4]:
			play_field_cue(5 if o.k == 2 else 6, o["from"].x, -1.7 if o.side < 0 else 0.)
		if firing and not o.a.alive:
			shots.erase(o)
			continue
		if o.base < 0 and o.dur < 0.1:
			o.dst = o.b.pos
		if o.age >= o.dur:
			impact(o)
			shots.erase(o)
			if end != "":
				break
	if clock <= 0 and end == "":
		var score = forts[2].hp - forts[0].hp + forts[1].side * 50
		end = loc("ZAFER", "VICTORY") if score > 0 else (loc("YENİLGİ", "DEFEAT") if score < 0 else loc("BERABERE", "DRAW"))


func box(r, c, edge = Color.TRANSPARENT, rad = 12):
	var s = StyleBoxFlat.new()
	s.bg_color = c
	s.set_corner_radius_all(rad)
	s.set_border_width_all(2 if edge.a > 0 else 0)
	s.border_color = edge
	draw_style_box(s, r)


func stroke(p, q, c, width):
	draw_line(p, q, c, width, true)


func dot(p, r, c):
	draw_circle(p, r, c, true, -1, true)


func warrior(tex, k, frame, p, size, dir, tint = Color.WHITE):
	var cut = [0, 160, 308, 480, 640, 800]
	var xs = [
		[0, 160, 320, 480, 640],
		[0, 160, 318, 475, 640],
		[0, 158, 313, 463, 602],
		[0, 160, 320, 480, 640],
		[0, 160, 320, 480, 640]
	][k]
	var src = Rect2(xs[frame], cut[k], xs[frame + 1] - xs[frame], cut[k + 1] - cut[k])
	var dims = src.size * size / 160.0
	draw_set_transform(p, 0, Vector2(dir, 1))
	draw_texture_rect_region(tex, Rect2(Vector2(-dims.x * 0.5, -dims.y), dims), src, tint)
	draw_set_transform(Vector2.ZERO)


func icon(i, r):
	draw_texture_rect_region(ICON, r, Rect2((i % 2) * 192, 192 if i >= 2 else 0, 192, 192))


const PANEL = preload("res://wood.png")
const TITLE = preload("res://lora/Lora_700Bold.ttf")
const FACE = preload("res://manrope/Manrope_700Bold.ttf")
const BRASS = Color("c48847")
const HL = Color("ffe2a1")
const DARK = Color("170d09")
const GREEN = Color("075a52")
var off = 0.


# Metni iki kat boyutta rasterleştirip ekran pikseline oturt.
func txt(s, x, y, size, c = W, w = 400, f = FACE, shade = true):
	var sz = int(size * 2.)
	var wide = f.get_string_size(s, HORIZONTAL_ALIGNMENT_LEFT, -1, sz).x
	if wide > w * 2.:
		sz = int(sz * w * 2. / wide)
	var pt = Vector2(round(x * 2 - w), round(y * 2))
	draw_set_transform(Vector2(0, off), 0, Vector2(.5, .5))
	if shade:
		draw_string(f, pt + Vector2(0, 2), s, HORIZONTAL_ALIGNMENT_CENTER, w * 2, sz, Color("130706dd"))
	draw_string(f, pt, s, HORIZONTAL_ALIGNMENT_CENTER, w * 2, sz, c)
	draw_set_transform(Vector2(0, off))


func border(r, k):
	var a = r.position
	var b = r.end
	return PackedVector2Array(
		[
			Vector2(a.x + k, a.y),
			Vector2(b.x - k, a.y),
			Vector2(b.x, a.y + k),
			Vector2(b.x, b.y - k),
			Vector2(b.x - k, b.y),
			Vector2(a.x + k, b.y),
			Vector2(a.x, b.y - k),
			Vector2(a.x, a.y + k),
			Vector2(a.x + k, a.y)
		]
	)


func panel(r, c, lit = false, k = 9.):
	var p = border(r, k)
	var under = border(Rect2(r.position + Vector2(0, 2), r.size), k)
	draw_colored_polygon(under, Color("0e0809c8"))
	draw_colored_polygon(p, c)
	draw_polyline(p, Color("3b1908"), 4., true)
	draw_polyline(p, Color("e6a652") if lit else Color("9e6636"), 2.15 if lit else 1.35, true)
	draw_polyline(p.slice(5, 9), Color("ffe3a1") if lit else BRASS, 1.1, true)
	draw_polyline(p.slice(0, 3), HL if lit else Color("cca160"), 1.15, true)
	var inner = border(r.grow(-3.), k - 1.2)
	draw_polyline(inner, Color("ffdfa685") if lit else Color("efcd943b"), .75, true)
	stroke(
		Vector2(r.position.x + k + 2, r.position.y + 4),
		Vector2(r.end.x - k - 2, r.position.y + 4),
		Color("fffbc325"),
		1.
	)


func gem(x, y, r, c):
	var v = Vector2(x, y)
	for bef in [r + 1.2, r, r - .95]:
		var a = PackedVector2Array(
			[
				v + Vector2.UP * bef,
				v + Vector2.RIGHT * bef,
				v + Vector2.DOWN * bef,
				v + Vector2.LEFT * bef
			]
		)
		draw_colored_polygon(a, DARK if bef > r else (G if bef == r else c))
	stroke(v + Vector2(-r * .53, 0), v + Vector2(0, -r * .53), Color("fffde8dd"), 1.2)


func bar(r, c, pct):
	box(r, Color("0c0504"), Color.TRANSPARENT, 2)
	if pct > 0:
		var w = (r.size.x - 2) * pct
		draw_rect(Rect2(r.position + Vector2.ONE, Vector2(w, r.size.y - 2)), c)
		draw_rect(Rect2(r.position + Vector2.ONE, Vector2(w, 1.2)), Color("fff1c875"))


func status():
	off = top_inset
	draw_set_transform(Vector2(0, off))
	if off > 0:
		draw_rect(Rect2(-base_x, -off, 540. + base_x * 2, off), Color(.022, .037, .052, .9))
	for i in 40:
		draw_rect(
			Rect2(-base_x, i * 3, 540 + 2 * base_x, 3.05),
			Color(.022, .037, .052, .90 * pow(1. - i / 40., 1.85))
		)
	txt(loc("KALE MEYDANI", "CASTLE FIELD"), 105, 39, 17, HL, 177, TITLE)
	for i in [-1, 1]:
		stroke(Vector2(270 + i * 52, 31), Vector2(270 + i * 78, 31), BRASS, 2)
		gem(270 + i * 66, 31, 5, GREEN)
	panel(Rect2(215, 9, 110, 45), Color("09201eee"), true, 12)
	txt(
		"%d:%02d" % [int(ceil(clock) / 60.), int(ceil(clock)) % 60],
		270,
		42,
		29,
		HL if clock > 20 else R,
		98,
		TITLE
	)
	panel(Rect2(483, 10, 43, 42), Color("0c191bf6"), false, 9)
	for x in [497, 507]:
		box(Rect2(x, 22, 5, 18), HL, Color.TRANSPARENT, 1)
	for i in 3:
		var f = forts[i]
		var x = 14 + 173 * i
		var tone = [Color("ffbc49"), Color("12e1cf"), Color("fe5344")][f.side if f.side >= 0 else 2]
		var bg = [Color("322316ef"), Color("032c30f5"), Color("400d14f5")][f.side if f.side >= 0 else 2]
		panel(Rect2(x, 66, 166, 45), bg, goal == i, 8)
		txt(NAME[i], x + 47, 90, 17, W, 76)
		txt(str(f.hp), x + 126, 91, 20, HL, 61, TITLE)
		bar(Rect2(x + 11, 97, 144, 7), tone, float(f.hp) / f.max)
		if i == goal:
			gem(x + 83, 66, 5, tone)


func hud():
	status()
	off = pad
	draw_set_transform(Vector2(0, pad))
	if bottom_safe > 0.:
		draw_rect(Rect2(-base_x, 959, 540 + 2 * base_x, bottom_safe + 2), Color("140c08"))
		stroke(Vector2(132, 960), Vector2(408, 960), BRASS, 1.2)
	var line = loc("KALEM yazıp ilk okçunu gönder", "Spell STONE to deploy an archer")
	if started or command != 0:
		line = (
			[loc("Hedef   ·   ", "Target   ·   "), loc("Savun   ·   ", "Defend   ·   "), loc("Onar   ·   ", "Repair   ·   ")][command]
			+ [loc("Rakip kale", "Rival castle"), loc("Köprü", "Bridge"), loc("Kalen", "Your castle")][goal]
		)
		if clock < 20:
			line += loc("   •   Son saniyeler", "   •   Final seconds")
	if note_time > 0:
		line = cue
	var width = clampf(
		FACE.get_string_size(line, HORIZONTAL_ALIGNMENT_LEFT, -1, 34).x * .5 + 55., 175., 489.
	)
	panel(Rect2(270 - width * .5, 595, width, 37), Color("150f0ce9"), false, 14.)
	txt(line, 270, 620, 17, W, width - 27)
	if base_x > 0:
		draw_texture_rect(PANEL, Rect2(-base_x, 642, 540 + 2 * base_x, 318), false, Color("523c30"))
	draw_texture_rect(PANEL, Rect2(0, 642, 540, 318), false, Color("dfd7ce"))
	for i in 3:
		var x = 25 + 166 * i
		panel(Rect2(x, 664, 158, 43), GREEN if i == command else Color("201414d8"), i == command)
		icon(i + 1, Rect2(x + 15, 666, 38, 38))
		txt([loc("Saldır", "Attack"), loc("Savun", "Defend"), loc("Onar", "Repair")][i], x + 96, 692, 20, HL if i == command else W, 91, TITLE)
	var w = word()
	var valid = lex[racks[hints % racks.size()]].has(w)
	box(Rect2(96, 722, 348, 52), Color("180d09cc"), Color("714225"), 8)
	txt(loc("İpucu", "Hint"), 56, 754, 17, HL, 68)
	txt(loc("Sil", "Clear"), 482, 754, 17, HL, 60)
	if w == "":
		txt(
			loc("K   A   L   E   M", "S   T   O   N   E") if not started else loc("Harfleri seç", "Pick letters"),
			270,
			756,
			21,
			Color("e5c6a0"),
			306,
			TITLE
		)
	else:
		for i in chosen.size():
			var x = 270 - chosen.size() * 24 + i * 48
			panel(Rect2(x + 3, 726, 42, 43), Color("05443d") if valid else Color("302320"), valid, 5)
			txt(w[i], x + 24, 756, 25, W, 40, TITLE)
	for i in 7:
		var x = 21 + 72 * i
		if i in chosen:
			box(Rect2(x + 3, 794, 60, 71), Color("170d0dda"), Color("6b4727"), 9)
			txt(rack[i], x + 33, 840, 32, Color("956a49"), 56, TITLE)
		else:
			icon(0, Rect2(x - 6, 781, 79, 94))
			txt(rack[i], x + 33, 838.5, 36, Color("fff4cf"), 60, TITLE, false)
			txt(rack[i], x + 33, 837, 36, Color("381e0c"), 60, TITLE, false)
	panel(Rect2(29, 883, 65, 54), Color("2b1810"), false, 13)
	stroke(Vector2(48, 910), Vector2(73, 910), HL, 3)
	draw_polyline(
		PackedVector2Array([Vector2(58, 900), Vector2(47, 910), Vector2(58, 920)]), HL, 3, true
	)
	var caption = loc("En az 3 harf seç", "Pick at least 3 letters")
	if w.length() >= 3:
		caption = loc("Kelimeyi değiştir", "Change the word")
		if valid:
			caption = (
				loc(U[w.length() - 3] + " gönder", "Deploy " + U[w.length() - 3])
				if command != 2
				else loc("Onar  +", "Repair  +") + str(min(w.length() * 10, forts[goal].max - forts[goal].hp))
			)
	panel(Rect2(110, 883, 399, 54), Color("006d5b") if valid else Color("0e2929"), true, 18.)
	for x in [126, 493]:
		gem(x, 910, 5., GREEN)
	if valid and command != 2:
		warrior(ARMY, w.length() - 3, 2, Vector2(176, 935 + pad), 52, 1)
	txt(caption, 325 if valid else 309, 918, 23, HL if valid else Color("e6d2af"), 273, TITLE)
	off = 0.
	draw_set_transform(Vector2.ZERO)
	if frozen or (end != "" and victory_delay <= 0):
		draw_rect(Rect2(-base_x, 0, 540 + base_x * 2, height), Color("05090dbd"))
		off = pad * .5
		draw_set_transform(Vector2(0, off))
		draw_texture_rect(PANEL, Rect2(22, 247, 496, 433), false)
		txt(loc("Mola", "Paused") if frozen else end, 270, 337, 37, HL, 450, TITLE)
		if frozen:
			txt(loc("Köprüyü al, rakip kaleyi yık.", "Take the bridge and breach the keep."), 270, 387, 22, W, 434)
			txt(loc("Süre biterse kale canları sayılır.", "When time runs out, health counts."), 270, 425, 19, W, 440)
			txt(loc("Köprüyü tutan taraf 50 puan alır.", "Hold the bridge for 50 bonus points."), 270, 457, 19, HL, 445)
		else:
			txt(loc("%d kelime  ·  %d saniye", "%d words  ·  %d seconds") % [played.size(), int(elapsed)], 270, 390, 23, W, 440)
			txt(loc("Kalen  %d     •     Rakip  %d", "You  %d     •     Rival  %d") % [forts[2].hp, forts[0].hp], 270, 433, 20, HL, 438)
		panel(Rect2(131, 498, 278, 62), GREEN, true, 16)
		txt(loc("Devam et", "Resume") if frozen else loc("Tekrar oyna", "Play again"), 270, 538, 25, HL, 260, TITLE)
		panel(Rect2(131, 579, 278, 59), Color("231711"), false, 15)
		txt(loc("Menüye dön", "Back to menu"), 270, 616, 22, W, 260, TITLE)
		off = 0.
		draw_set_transform(Vector2.ZERO)


func _draw():
	draw_effects()
	hud()


var glowtex: GradientTexture2D
var explosions = []
var haze: GradientTexture2D


func kernel(palette, offsets):
	var tex = GradientTexture2D.new()
	tex.width = 192
	tex.height = 192
	tex.fill = GradientTexture2D.FILL_RADIAL
	tex.fill_from = Vector2(.5, .5)
	tex.fill_to = Vector2(1., .5)
	tex.gradient = Gradient.new()
	tex.gradient.colors = palette
	tex.gradient.offsets = offsets
	return tex


func init_fx():
	glowtex = kernel(
		PackedColorArray([Color.WHITE, Color(1, 1, 1, .64), Color(1, 1, 1, .18), Color(1, 1, 1, 0)]),
		PackedFloat32Array([0, .14, .48, 1.])
	)
	haze = kernel(
		PackedColorArray([Color.WHITE, Color(1, 1, 1, .66), Color(1, 1, 1, 0)]),
		PackedFloat32Array([0, .54, 1.])
	)


func glow(p, r, c, soft = true):
	draw_texture_rect(
		glowtex if soft else haze, Rect2(p - Vector2.ONE * r, Vector2.ONE * r * 2), false, c
	)


func local_project(v):
	return field.project(v) - Vector2(base_x, 0)


func detonate(o):
	var heavy = o.k == 4
	var hit = field.dest(o)
	var scale_fx = 1. if heavy else (.51 if o.k == 2 else .38)
	if o.base == 2:
		hit = Vector3(0, 1.0, -3.2)
	if o.base == 0 and forts[0].hp <= o.damage:
		scale_fx = 1.85
	explosions.append({"v": hit, "at": t, "s": scale_fx, "melee": o.k not in [2, 4]})


func flames(p, r, amount, seconds):
	for j in 13:
		var a = fposmod(seconds * 1.93 + j * .371, 1.)
		var b = sin(j * 4.14 + seconds * 2.6) * .93
		var k = p + Vector2(b * (.76 - a * .45) + .23 * a, -a * 1.61 + .03 * cos(j * 71.)) * r
		glow(k, r * (.63 - .38 * a), Color(1., .244, .012, (1. - a) * amount), false)
		glow(k, r * (.57 - .44 * a), Color(1., .864, .232, (1. - a) * amount))


func draw_effects():
	for i in 40:
		var fp = Vector3(
			-9. + 18. * fposmod(i * .68144, 1.) + .33 * sin(t * 3. + i),
			.51 + 7.28 * fposmod(t * .12 + i * .282842, 1.),
			-18.2
		)
		var p = local_project(fp)
		var k = .35 + .24 * sin(i + t * 6.)
		glow(p, 5., Color(1., .427, .016, k))
		dot(p, .69, Color(1., .77, .21, k * 1.52))

	if not started:
		var c = local_project(field.intro[0].ball.global_position)
		glow(c, 83., Color(1., .308, .03, .21))
		flames(c - Vector2(0, 20), 25., .81, t)
	for o in shots:
		if o.age < 0 or not o.has("origin"):
			continue
		var u = clampf(o.age / o.dur, 0, 1)
		var p3 = field.trajectory(o, u)
		var head = local_project(p3)
		var heavy = o.k == 4
		var px = field.focal / maxf(1., field.cam.position.z - p3.z)
		var r = clampf(px * (.261 if heavy else .056), 2.6, 39.)
		var targ = local_project(field.trajectory(o, u + .024))
		var direction = head.direction_to(targ)
		var perp = direction.orthogonal()
		var span = .48 if heavy else .355
		var n = 32 if heavy else 15
		for j in range(n, 0, -1):
			var a = j / float(n)
			var age_fraction = maxf(.0, u - span * a)
			var m = local_project(field.trajectory(o, age_fraction))
			if u - span * a < 0.:
				continue
			var fade = 1. - a
			if heavy:
				fade *= smoothstep(.46, 1.41, head.distance_to(m) / r)
			if heavy:
				var wav = sin(t * 32. + j * 2.36)
				var pos = m + perp * r * .39 * wav - Vector2(0, 13. * a)
				glow(pos, r * (1. + 1.31 * a), Color(.216, .128, .091, .239 * fade), false)
				glow(pos, r * (1.32 + wav * .24), Color(1., .246, .018, .8 * fade), false)
				glow(m, r * (.84 + wav * .24), Color(1., .876, .285, .83 * fade))
				var c = m + perp * r * sin(j * 7.67 + t * 8.) * (1.22 + a)
				stroke(c, c - direction * (2. + r * .317), Color(1., .705, .186, fade), 1.25)
			else:
				var tip = local_project(field.trajectory(o, age_fraction + span / n))
				stroke(m, tip, Color(1., .54, .09, fade * .83), 1. + fade * 3.2)
				stroke(m, tip, Color(1., .937, .709, fade), 1.38)
		glow(head, r * 3., Color(1., .344, .034, .14 if heavy else .6))
		if heavy:
			var start = direction.angle() + 1.45
			draw_arc(head, r * .961, start, start + 3.32, 32, Color(1., .695, .16, .84), r * .135, true)
		else:
			glow(head + direction * .49 * px, 11., Color(1., .843, .414, .97))
	for b in explosions:
		var age = t - b.at
		var pos = local_project(b.v)
		var r = clampf(field.focal / maxf(2., field.cam.position.z - b.v.z) * 1.43, 42., 91.) * b.s
		var h = clampf(1. - age * 1.16, 0, 1)
		for a in units:
			var body = field.ground(a.pos)
			if body.z < b.v.z + .7:
				continue
			var at = local_project(body + Vector3.UP * (1.59 if a.k == 3 else 1.10))
			var rad = field.focal / maxf(1., field.cam.position.z - body.z)
			if absf(at.x - pos.x) < rad * .339 and absf(at.y - pos.y) < rad * .834:
				h *= .25
				if b.melee:
					h = 0.
		if h < .01:
			continue
		if b.melee:
			var arc = Vector2.from_angle(1.17 + b.at)
			var trail = pos - arc.orthogonal() * r * 1.4
			draw_arc(
				trail,
				r * 1.4,
				arc.angle() + age * 2.3 - 1.,
				arc.angle() + age * 2.3 + .18,
				20,
				Color(1., .89, .67, maxf(0., 1. - age * 5.)),
				2.7,
				true
			)
		if not b.melee:
			for j in 9:
				var p = (
					pos
					+ Vector2(sin(j * 2.64) * (age + .12), cos(j * 1.73) * age * .4 - age * 1.267) * r
				)
				glow(p, r * (.245 + age * .81), Color(.237, .202, .182, .36 * h), false)
			glow(pos, r * 2.41, Color(1., .234, .011, h * h * .7))
			flames(pos, r * (.74 + age * .42), h * h * 1.65, age)
		glow(pos, r * 1.79, Color(1., .767, .219, maxf(0., 1. - age * 4.)))
		glow(pos, r, Color(1., .956, .753, maxf(0., 1. - age * 5.)), false)
		for i in 26:
			var d = Vector2.from_angle(i * 2.3999 + b.at * 1.5)
			var speed = r * (1.68 + 1.04 * cos(i * 13.))
			var vel = d * speed + Vector2(0, r * 3.3 * age)
			var particle = pos + d * speed * age + Vector2(0, r * 1.65 * age * age)
			if i % 4 == 0 and not b.melee:
				stroke(particle, particle - vel * .024, Color(.165, .083, .042, h), 4. * h)
			else:
				glow(particle, 6. * h, Color(1., .401, .031, h))
				stroke(particle, particle - vel * .051, Color(1., .903, .441, h), 1.99 * h)
	for a in units:
		if a.hp >= HP[a.k]:
			continue
		var xy = local_project(field.ground(a.pos) + Vector3.UP * (3.16 if a.k == 3 else 2.43))
		bar(Rect2(xy.x - 17, xy.y - 4, 34, 5), B if a.side == 1 else R, float(a.hp) / HP[a.k])
	for a in pop:
		var pt = local_project(field.ground(a.p) + Vector3.UP * 2.86)
		if a.id == 0:
			pt = local_project(Vector3(0., 3., -18.8))
		if a.id == 2:
			pt = Vector2(410., 521. + pad)
		pt.x = clampf(pt.x, 53, 487)
		pt.y = clampf(pt.y - 43. * (1. - a.life), 158, 565 + pad)
		var w = 80 if a.s.length() > 4 else 51
		panel(Rect2(pt.x - w * .5, pt.y - 21, w, 30), Color("23140ee8"), false, 7)
		txt(a.s, pt.x, pt.y + 1, 18, a.c, w - 5)


# Normal oynanışta hamleler yalnızca oyuncudan gelir. --film, aynı komutları örnek maçta çağırır.
func _physics_process(dt):
	if frozen or (end != "" and victory_delay <= 0):
		return
	victory_delay = maxf(0, victory_delay - dt)
	t += dt
	if demo and end == "":
		if hints == 0 and t > .66 and chosen.size() < 5 and t > .66 + .147 * chosen.size():
			tap(Vector2(53. + 72 * chosen.size(), 822 + pad))
		if hints == 0 and t > 1.65:
			submit()
		if hints == 1 and t > 3.2:
			suggest()
		if hints == 1 and t > 3.7:
			submit()
		if hints == 2 and t > 5.13:
			chosen.clear()
			for ch in loc("KARTAL", "SCOUT"):
				for i in 7:
					if rack[i] == ch and not chosen.has(i):
						chosen.append(i)
						break
		if hints == 2 and t > 5.7:
			submit()
		if hints == 3 and t > 7.55:
			suggest()
		if hints == 3 and t > 8.16:
			submit()
		if hints == 4 and t > 10.21:
			suggest()
		if hints == 4 and t > 10.75:
			submit()
	note_time -= dt
	if started and end == "":
		step_game(dt)
	for a in pop:
		a.p.y -= dt * 39
		a.life -= dt
	pop = pop.filter(func(a): return a.life > 0)
	for a in stars:
		a.p += a.v * dt
		a.v.y += dt * 220
		a.life -= dt
	stars = stars.filter(func(a): return a.life > 0)
	explosions = explosions.filter(func(b): return t - b.at < .847)
	field.sync(self, dt)
	queue_redraw()


func checks():
	assert(field.parts.size() == 23)
	assert(racks.size() == 32)
	assert(AudioServer.is_bus_mute(0) == ("--quiet-fx" in OS.get_cmdline_user_args()))
	for r in racks:
		assert(r.length() == 7)
	for i in 8:
		assert(sound[i].stream != null)
	# Hem ilk hem de uzun ekran yerleşiminde aynı dokunma alanları sınanır.
	var initial_pad = pad
	for extra in [0., 240.]:
		pad = extra
		reset()
		tap(Vector2(56., 750. + pad))
		assert(word() == opening)
		tap(Vector2(270, 750. + pad))
		assert(word() == loc("KAEM", "STNE"))
		tap(Vector2(55., 910. + pad))
		assert(word() == loc("KAE", "STN"))
		tap(Vector2(489., 750. + pad))
		assert(word() == "")
		tap(Vector2(268., 685. + pad))
		assert(command == 1 and goal == 2)
		tap(Vector2(78., 685. + pad))
		assert(command == 0 and goal == 1)
		tap(Vector2(504., 30. + top_inset))
		assert(frozen)
		tap(Vector2(87, 730 + pad))
		assert(frozen)
		tap(Vector2(278., 545. + pad * .5))
		assert(not frozen)
		end = loc("ZAFER", "VICTORY")
		tap(Vector2(278., 545. + pad * .5))
		assert(end == "")
	pad = initial_pad
	print("PASS - UI layouts, deletion, hint, commands, pause, restart")
	for k in [2, 4]:
		reset()
		add_unit(1, k, 0, 0)
		var seen = false
		for i in 430:
			step_game(1. / 60.)
			field.sync(self, 1. / 60.)
			for o in shots:
				if o.has("origin") and o.k == k:
					assert(field.trajectory(o, 0.).distance_to(o.origin) < .0001)
					assert(field.trajectory(o, 1.).distance_to(field.dest(o)) < .0001)
					assert(field.trajectory(o, .5).y > max(o.origin.y, o.aim.y))
					seen = true
			if seen:
				break
		assert(seen)
	print("PASS - arrow and stone launch, arc, impact")
	reset()
	add_unit(1, 4, 0, 0)
	add_unit(1, 4, 0, 0)
	add_unit(1, 0, 0, 0)
	add_unit(-1, 3, 0, 2)
	for n in 480:
		step_game(1.0 / 60.0)
		for a in units:
			if a.walk:
				assert(a.face.dot(a.velocity.normalized()) > 0.999)
			for b in units:
				if b != a:
					assert(a.pos.distance_to(b.pos) >= RAD[a.k] + RAD[b.k] - 0.01)
	assert(units.any(func(u): return u.k == 4 and u.action > 0))
	print("PASS - travel alignment, separation, artillery")
	reset()
	for i in 5:
		tap(Vector2(53 + 72 * i, 815 + pad))
	assert(word() == opening)
	tap(Vector2(300, 914 + pad))
	assert(started and units[0].k == 2)
	_notification(NOTIFICATION_WM_GO_BACK_REQUEST)
	assert(frozen)
	var saved_clock = clock
	_physics_process(0.2)
	assert(clock == saved_clock)
	tap(Vector2(270, 530 + pad * .5))
	assert(not frozen)
	for i in 320:
		step_game(1.0 / 60.0)
	assert(forts[1].side == 1)
	for i in 7600:
		if end != "":
			break
		if i % 300 == 0:
			suggest()
			submit()
		step_game(1.0 / 60.0)
	assert(end != "")
	print("PASS - first word, archer, capture, match end: ", end)
	reset()
	for i in 64:
		suggest()
		assert(word().length() >= 3 and lex[racks[hints % racks.size()]].has(word()))
		units.clear()
		submit()
		assert(hints == i + 1)
	reset()
	forts[2].hp = 91
	tap(Vector2(440, 681 + pad))
	suggest()
	submit()
	assert(forts[2].hp == 141)
	for player in sound:
		player.stop()
	print("PASS - racks and repairs")
	await get_tree().create_timer(0.35).timeout
	get_tree().quit()
