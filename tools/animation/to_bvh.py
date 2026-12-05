"""Converte animacao 3D (FBX do Mixamo, GLB/GLTF do Quaternius/KayKit) em BVH, para o retarget.py.

Roda dentro do Blender, sem janela:
    blender --background --factory-startup --python to_bvh.py -- <entrada.fbx|.glb|.gltf> <saida.bvh>
Com varias animacoes no arquivo (GLB), grava uma BVH por acao: <saida>_<nome da acao>.bvh.
"""
import os
import sys

import bpy

argv = sys.argv[sys.argv.index("--") + 1:]
src, out = argv[0], argv[1]

bpy.ops.wm.read_factory_settings(use_empty=True)
ext = os.path.splitext(src)[1].lower()
if ext == ".fbx":
    bpy.ops.import_scene.fbx(filepath=src, automatic_bone_orientation=True)
else:
    bpy.ops.import_scene.gltf(filepath=src)

arm = next(o for o in bpy.context.scene.objects if o.type == "ARMATURE")
bpy.context.view_layer.objects.active = arm
arm.select_set(True)
actions = [a for a in bpy.data.actions] or [None]
base = os.path.splitext(out)[0]
for i, act in enumerate(actions):
    if act is not None:
        if arm.animation_data is None:
            arm.animation_data_create()
        arm.animation_data.action = act
        f0, f1 = (int(round(v)) for v in act.frame_range)
    else:
        f0, f1 = bpy.context.scene.frame_start, bpy.context.scene.frame_end
    path = out if len(actions) == 1 else "%s_%s.bvh" % (base, "".join(c if c.isalnum() else "_" for c in act.name))
    bpy.ops.export_anim.bvh(filepath=path, frame_start=f0, frame_end=f1, root_transform_only=False, global_scale=1.0)
    print("BVH:", path, f0, f1)
