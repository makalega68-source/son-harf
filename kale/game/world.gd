extends Node3D
const HERALDRY = preload("res://heraldry.png")
const OAK = preload("res://mat2.webp")
const BATTLE = preload("res://valley.png")
var centre = Vector2.ZERO
var focal = 550.
var cam = Camera3D.new()
var parts = {}
var mats = {}
var actors = {}
var fallen = []
var sky = ShaderMaterial.new()
var contact = ShaderMaterial.new()
var standard
var intro = []
var flight = []
var age = 0.0
var focus = 0.0
var lean = 0.
var zoom = 0.0


# Her hareketli eklem için bir indeksli yüzey. Aynı ağları tüm birlikler paylaşır.
func _ready():
	var file = FileAccess.open("res://court.meshbin", FileAccess.READ)
	while file.get_position() < file.get_length():
		var ln = file.get_32()
		var v = file.get_32()
		var i = file.get_32()
		var key = file.get_buffer(ln).get_string_from_ascii()
		var arrays = []
		arrays.resize(Mesh.ARRAY_MAX)
		arrays[Mesh.ARRAY_VERTEX] = file.get_buffer(12 * v).to_vector3_array()
		arrays[Mesh.ARRAY_NORMAL] = file.get_buffer(12 * v).to_vector3_array()
		arrays[Mesh.ARRAY_TEX_UV] = file.get_buffer(8 * v).to_vector2_array()
		arrays[Mesh.ARRAY_TEX_UV2] = file.get_buffer(8 * v).to_vector2_array()
		arrays[Mesh.ARRAY_INDEX] = file.get_buffer(4 * i).to_int32_array()
		var mesh = ArrayMesh.new()
		mesh.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arrays)
		parts[key] = mesh
	for s in [-1, 0, 1]:
		var mat = ShaderMaterial.new()
		mat.shader = preload("res://armour.gdshader")
		mat.set_shader_parameter("side", float(s))
		mat.set_shader_parameter("heraldry", HERALDRY)
		mat.set_shader_parameter("oak", OAK)
		mats[s] = mat
	add_child(cam)
	cam.keep_aspect = Camera3D.KEEP_WIDTH
	cam.current = true
	var sun = DirectionalLight3D.new()
	add_child(sun)
	sun.look_at(Vector3(.84, -.76, .49))
	sun.shadow_enabled = true
	sun.directional_shadow_max_distance = 25.0
	sun.directional_shadow_mode = DirectionalLight3D.SHADOW_PARALLEL_2_SPLITS
	sun.directional_shadow_split_1 = .445
	sun.shadow_bias = .035
	sun.shadow_normal_bias = .52
	sky.shader = preload("res://valley.gdshader")
	sky.set_shader_parameter("art", BATTLE)
	for i in 2:
		var plate = MeshInstance3D.new()
		plate.mesh = QuadMesh.new()
		plate.mesh.size = Vector2(60, 60) if i == 0 else Vector2(44, 23.2)
		add_child(plate)
		plate.position = Vector3(0, 0, -19.21) if i == 0 else Vector3(0, 0, -7.6)
		if i == 1:
			plate.rotation.x = -PI * .5
		plate.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
		plate.material_override = sky
	contact.shader = preload("res://shadow.gdshader")
	standard = piece(self, "standard", Vector3(-2.11, 0, -10.55), 0)
	standard.rotation.y = -.25
	for item in [
		[4, -1.06, -5.25, -.11, 1],
		[0, .51, -4.54, .26, 1],
		[2, 1.44, -10.22, .24, 1],
		[0, -.39, -10.1, -.075, 1],
		[0, -.72, -16.75, PI, -1],
		[1, .75, -17.1, PI, -1]
	]:
		var r = make_rig(item[0], item[4])
		r.root.position = Vector3(item[1], 0, item[2])
		r.root.rotation.y = item[3]
		r.base = r.root.position
		intro.append(r)


func piece(parent, key, p, s):
	var obj = MeshInstance3D.new()
	obj.mesh = parts[key]
	obj.material_override = mats[s]
	parent.add_child(obj)
	obj.position = p
	return obj


func joint(parent, p):
	var n = Node3D.new()
	parent.add_child(n)
	n.position = p
	return n


func make_rig(k, s):
	var root = joint(self, Vector3.ZERO)
	var shadow = MeshInstance3D.new()
	shadow.mesh = QuadMesh.new()
	shadow.mesh.size = (
		Vector2(2.89, 3.77) if k == 4 else (Vector2(1.53, 3.18) if k == 3 else Vector2(1.48, 1.084))
	)
	shadow.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	shadow.material_override = contact
	root.add_child(shadow)
	shadow.rotation.x = -PI * .5
	shadow.position = Vector3(.055, .016, .021)
	var r = {"root": root, "k": k, "arms": [], "legs": [], "wheels": [], "hooves": []}
	if k == 4:
		piece(root, "engine", Vector3.ZERO, s)
		for i in [-1, 1]:
			for j in [-1, 1]:
				var hub = joint(root, Vector3(i * .698, .468, j * .884))
				piece(hub, "wheel", Vector3.ZERO, s).rotation.y = PI if i < 0 else 0.0
				r.wheels.append(hub)
		r.lever = piece(root, "lever", Vector3(0, 1.473, 0), s)
		r.ball = piece(r.lever, "rock", Vector3(0, .375, 1.29), s)
		return r
	if k == 3:
		r.horse = piece(root, "steed", Vector3.ZERO, s)
		r.tail = piece(r.horse, "tail", Vector3(0, 1.44, .882), s)
		for i in [-1, 1]:
			for j in [-1, 1]:
				var top = piece(root, "hock", Vector3(i * .215, 1.20, j * .639), s)
				var low = piece(top, "hoof", Vector3(0, -.592, 0), s)
				r.hooves.append([top, low])
	r.hip = joint(root, Vector3(0, .942, 0))
	r.body = piece(r.hip, "torso", Vector3.ZERO, s)
	r.head = piece(r.body, "helm", Vector3(0, .793, -.024), s)
	piece(r.head, "hood" if k == 2 else "plume", Vector3.ZERO, s)
	r.cape = piece(r.body, "cloak", Vector3(0, .564, .16), s)
	if k == 2:
		var q = piece(r.body, "quiver", Vector3(-.166, .103, .283), s)
		q.rotation = Vector3(.205, 0, -.579)
	for i in [-1, 1]:
		var thigh = piece(r.hip, "thigh", Vector3(i * .134, 0, 0), s)
		var shin = piece(thigh, "shin", Vector3(0, -.45, 0), s)
		r.legs.append([thigh, shin])
		var arm = piece(r.body, "upper", Vector3(i * .331, .479, -.005), s)
		var fore = piece(arm, "fore", Vector3(0, -.307, 0), s)
		r.arms.append([arm, fore])
		var hand = joint(fore, Vector3(0, -.323, -.022))
		if i == 1 and k != 2:
			r.weapon = piece(hand, "blade", Vector3.ZERO, s)
		if i == -1 and k == 1:
			r.shield = piece(hand, "shield", Vector3(-.084, 0, -.126), s)
		if i == -1 and k == 2:
			r.bow = piece(hand, "bow", Vector3.ZERO, s)
	return r


func animate(r, step, stride, swing, hit, atk_age):
	var k = r.k
	var breath = sin(3.1 * age + r.root.position.x * 5.71)
	if k == 4:
		for hub in r.wheels:
			hub.rotation.x = -step * .043 / .47
		r.lever.rotation.x = (
			-.29 - 1.97 * (smoothstep(.135, .526, atk_age) - smoothstep(.752, 1.768, atk_age))
		)
		r.ball.visible = atk_age < .47 or atk_age > 1.81
		return
	var q = step * (.085 if k == 3 else .135)
	var walk = sin(q) * stride
	var lift = abs(cos(q)) * stride
	var power = 1.0 - swing / .46
	var draw = smoothstep(.0, .41, power) - smoothstep(.62, 1., power)
	var slash = sin(power * PI)
	var cut = smoothstep(.22, .736, power) - smoothstep(.736, 1., power)
	r.hip.position.y = (1.69 if k == 3 else .953) - .043 * lift + .007 * breath
	r.body.rotation = Vector3(
		-.052 - .132 * stride + hit * .8,
		-walk * .183 + slash * .45 - cut * .796,
		.017 * breath - .061 * walk
	)
	r.head.rotation = Vector3(.075 + stride * .08, -r.body.rotation.y * .79 + breath * .052, 0)
	r.cape.rotation.x = -.225 - stride * .461 - .056 * breath - (.382 if k == 3 else 0.)
	r.cape.rotation.z = .06 + .08 * walk
	for j in 2:
		var i = 2 * j - 1
		var leg = r.legs[j]
		var bend = stride * maxf(.0, -i * cos(q))
		leg[0].rotation = Vector3(.089 + .52 * i * walk + .393 * bend, 0, i * .071)
		leg[1].rotation.x = -.18 - bend * .925
		if k == 3:
			leg[0].rotation = Vector3(.81, .0, i * .75)
			leg[1].rotation = Vector3(-1.1, 0, -i * .56)
		var arm = r.arms[j]
		arm[0].rotation = Vector3(-.184 - i * walk * .503, -.05 * i, .175 * i)
		arm[1].rotation.x = .842 + .167 * i * walk
		if k == 2:
			arm[0].rotation.x += draw * (1.509 if j == 0 else -.179)
			arm[0].rotation.z += draw * i * (.26 if j == 0 else 1.052)
			arm[1].rotation.x += draw * (-.58 if j == 0 else 1.29)
			if j == 0:
				r.bow.rotation = Vector3(-arm[0].rotation.x - arm[1].rotation.x, 0, -.34 + .42 * draw)
		elif j == 1:
			arm[0].rotation.x += 2.04 * slash - 1.29 * cut
			arm[0].rotation.z += .17 + .19 * slash
			arm[1].rotation.x += .53 * draw - .79 * cut
			r.weapon.rotation = Vector3(-.27 + .44 * draw, -.31 + .59 * cut, .01)
		elif k == 1:
			arm[0].rotation.x = .18 + .49 * slash
			arm[0].rotation.z = -.47
			r.shield.rotation = Vector3(-arm[0].rotation.x - arm[1].rotation.x, .69, .34)
	if k == 3:
		r.tail.rotation.x = -.32 * stride + .12 * breath
		r.tail.rotation.z = .15 * walk
		r.horse.position.y = -.059 * lift
		r.horse.rotation.x = -.067 * walk
		for i in 4:
			var f = q + ([0., 2.41, 3.14, 5.55][i])
			r.hooves[i][0].rotation.x = stride * .603 * sin(f)
			r.hooves[i][1].rotation.x = stride * maxf(.0, cos(f)) * (-.645 if i % 2 == 0 else .645)


func ground(p):
	if p.x < 150:
		return Vector3(-1.78, 0, -10.55)
	return Vector3((p.x - 270) * .0218, 0, -4.69 + (p.y - 486) * .043)


func screen(p):
	return project(ground(p))


func project(p):
	return (
		centre
		+ Vector2(p.x - cam.position.x, cam.position.y - p.y) * focal / maxf(.23, cam.position.z - p.z)
	)


func dest(o):
	if o.base == 0:
		return Vector3(0, 2.47 if o.k == 4 else 1.52, -18.82)
	if o.base == 1:
		return Vector3(-1.72, 2.1, -10.55)
	if o.base == 2:
		return Vector3(0, 1.34, -2.65)
	return ground(o.dst) + Vector3.UP * 1.19


# Uçuşun başı silaha, sonu simülasyondaki hedefe karşılık gelir.
func trajectory(o, u):
	return o.origin.lerp(o.aim, u) + Vector3.UP * 4. * o.arc * u * (1. - u)


func sync(g, dt):
	age = g.t
	if not g.started:
		focus = 0.
		lean = 0.
		zoom = 0.
	for mat in mats.values():
		mat.set_shader_parameter("age", age)
	sky.set_shader_parameter("age", age)
	sky.set_shader_parameter("damage", 1. - g.forts[0].hp / 150.)
	sky.set_shader_parameter("breach", 1.25 - g.victory_delay if g.forts[0].hp == 0 else 0.)
	standard.material_override = mats[g.forts[1].side]
	var present = {}
	var rear = 180.
	var line = 0.
	var weights = 0.
	for a in g.units:
		rear = maxf(rear, a.pos.y)
		# Yatay ve dikey sahne ölçekleri farklıdır. Model yönü dünya hızını takip eder.
		var yaw = atan2(-a.face.x * .0218, -a.face.y * .043)
		if not a.has("actor"):
			var r = make_rig(a.k, a.side)
			a.actor = r.root
			r.root.rotation.y = yaw
			actors[r.root] = r
		var n = a.actor
		n.position = ground(a.pos)
		n.rotation.y = lerp_angle(n.rotation.y, yaw, 1. - exp(-dt * 24.))
		animate(actors[n], a.step, a.stride, a.swing, a.hurt, 2.2 - a.cool if a.action > 0 else 0.)
		present[n] = true
	for n in actors.keys():
		if not present.has(n):
			if not g.started:
				n.queue_free()
			else:
				fallen.append(
					{
						"model": n,
						"born": age,
						"base": n.position,
						"roll": 1. if n.position.x >= 0. else -1.
					}
				)
			actors.erase(n)
	for item in fallen.duplicate():
		var u = clampf((age - item.born) / .584, 0., 1.)
		if not g.started or u >= 1.:
			item.model.queue_free()
			fallen.erase(item)
		else:
			var m = item.model
			m.rotation.z = item.roll * smoothstep(.02, .86, u) * 1.54
			m.position = item.base + Vector3(0., -1.25 * smoothstep(.35, 1., u), .18 * u)
	for r in intro:
		var out = smoothstep(0., .60, g.elapsed)
		r.root.visible = out < 1.
		if r.root.visible:
			r.root.position = r.base + Vector3(sign(r.base.x) * 3.24, 0, 1.27) * out
			animate(r, 8.2 + sin(age * 1.93) * .76, .72, 0., 0., 0.)
	var j = 0
	for o in g.shots:
		if o.age < 0. or o.dur < .1:
			continue
		if j == flight.size():
			var p = joint(self, Vector3.ZERO)
			piece(p, "rock", Vector3.ZERO, 1)
			piece(p, "arrow", Vector3.ZERO, 1)
			flight.append(p)
		var obj = flight[j]
		j += 1
		obj.visible = true
		obj.get_child(0).visible = o.k == 4
		obj.get_child(1).visible = o.k == 2
		if not o.has("origin"):
			o.origin = ground(o.from) + Vector3.UP * (2.43 if o.k == 4 else 1.43)
			if o.a.has("actor") and actors.has(o.a.actor):
				var r = actors[o.a.actor]
				o.origin = r.ball.global_position if o.k == 4 else r.bow.global_position
			o.aim = dest(o)
			o.arc = 2.66 if o.k == 4 else .74
		var u = o.age / o.dur
		obj.position = trajectory(o, u)
		if o.k == 2:
			obj.look_at(trajectory(o, u + .01), Vector3.UP)
		else:
			obj.rotation = Vector3(4. * u, 2. * u, 7. * u)
	for i in range(j, flight.size()):
		flight[i].visible = false
	var h = g.height
	sky.set_shader_parameter("extension", minf(2.3, (h - 960.) * .005))
	var target = clampf((486. - rear) * .036, -.75, 4.9) if g.units.size() > 0 else 0.

	focus = lerpf(focus, target, minf(1., dt * (6.8 if target < focus else 1.7)))
	zoom = lerpf(zoom, 1.0 if g.started else 0., minf(1., dt * 2.6))
	# Birkaç birim yan yana ilerlerken kamera tek bir askeri sırayla seçmez.
	for a in g.units:
		var weight = 1. - smoothstep(0., 58., rear - a.pos.y)
		weights += weight
		line += (a.pos.x - 270.) * weight
	line /= maxf(.01, weights)
	var sideways = .0
	if g.started:
		sideways = (
			lerpf(.51, .39 * signf(line), smoothstep(11., 59., absf(line))) + .131 * sin(age * .81)
		)
	lean = lerpf(lean, sideways, minf(1., dt * 1.61))
	var horizon = 299. + (h - 960.) * .66
	var lens = 550. + zoom * 14. + (h - 960.) * .38 + 3. * sin(age * 1.64)
	cam.position = Vector3(lean + .053 * sin(age * .572), 2.25 + .012 * cos(age * .83), -focus)
	centre = Vector2(get_viewport().get_visible_rect().size.x * .25, horizon)
	focal = lens * centre.x / 270.
	var dx = cam.position.x / maxf(3., 19.2 - focus)
	centre.x += dx * focal
	cam.set_frustum(540. * .1 / lens, Vector2(-dx * .1, (horizon - h * .5) * .1 / lens), .1, 65.)
