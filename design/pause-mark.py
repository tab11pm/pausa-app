"""Render the pause symbol. blender -b --factory-startup -t 6 -P design/pause-mark.py -- /tmp/pause.png"""
import bpy
import sys
from math import radians
from mathutils import Vector

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.engine = 'CYCLES'
scene.cycles.samples = 20
scene.cycles.use_denoising = True
scene.render.resolution_x = scene.render.resolution_y = 448
scene.render.film_transparent = True
scene.render.image_settings.file_format = 'PNG'
scene.render.image_settings.color_mode = 'RGBA'
scene.view_settings.view_transform = 'AgX'
scene.view_settings.look = 'AgX - Medium High Contrast'
scene.world = bpy.data.worlds.new("Twilight")
scene.world.color = (.015, .019, .085)

def surface(name, base, metal, rough, glass):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    p = mat.node_tree.nodes.get('Principled BSDF').inputs
    p['Base Color'].default_value = (*base,1)
    p['Roughness'].default_value = rough
    p['Metallic'].default_value = metal
    p['Transmission Weight'].default_value = glass
    p['Coat Weight'].default_value = .7
    p['Coat Roughness'].default_value = .085
    p['IOR'].default_value = 1.47
    return mat

shell = surface("Crystal",(.75,.82,1),.19,.049,.96)
heart = surface("Pearl",(.81,.8,1),.57,.246,.04)
rig = bpy.data.objects.new("Symbol",None)
scene.collection.objects.link(rig)
rig.rotation_euler = tuple(map(radians,(-4,12,-27)))

for x in (-.58,.58):
    for mat,t in [(shell,0),(heart,.125)]:
        bpy.ops.mesh.primitive_cube_add(size=1)
        obj = bpy.context.object
        obj.dimensions = (.76-2*t,.64-2*t,2.38-2*t)
        bpy.ops.object.transform_apply(location=False,rotation=False,scale=True)
        obj.parent = rig
        obj.location = (x,0,0)
        obj.data.materials.append(mat)
        for f in obj.data.polygons:
            f.use_smooth = True
        bevel = obj.modifiers.new('Edges','BEVEL')
        bevel.segments = 12
        bevel.width = .195-t*.7
        bevel.harden_normals = True
        obj.modifiers.new('Normals','WEIGHTED_NORMAL')

def aim(obj):
    obj.rotation_euler = (-obj.location).to_track_quat('-Z','Y').to_euler()

def lamp(location,color,power,w,h):
    bpy.ops.object.light_add(type='AREA',location=location)
    light=bpy.context.object
    light.data.color=color
    light.data.energy=power
    light.data.shape='RECTANGLE'
    light.data.size=w
    light.data.size_y=h
    aim(light)
    light.rotation_euler.rotate_axis("Z",radians(41))

lamp((-3,-2.6,3),(.89,.97,1),610,5,2.4)
lamp((-3.6,-1.6,.02),(.13,.75,1),67,2,.42)
lamp((-3.2,-2.4,1.9),(.45,.61,1),130,2.5,1.4)
lamp((4,-1,2),(.46,.12,1),200,1,4)
lamp((2,2,1),(.62,.39,1),380,.2,4)
lamp((-3,1,1),(.03,.94,1),460,.6,3)
lamp((1,-1,-3),(.11,.24,1),130,2,.75)
lamp((0,2,-2),(.35,.15,1),320,.35,2)
lamp((-1.3,-4,-1.3),(.38,.08,1),205,1,1.5)
bpy.ops.object.camera_add(location=(0,-8,2))
scene.camera = bpy.context.object
scene.camera.data.lens = 90
aim(scene.camera)
scene.render.filepath = sys.argv[sys.argv.index('--')+1]
bpy.ops.render.render(write_still=True)
