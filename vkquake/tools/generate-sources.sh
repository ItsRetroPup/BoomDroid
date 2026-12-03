#!/bin/sh
# Makes the C files vkQuake's own build (Meson) would generate, so the Android build doesn't need
# Meson, glslang or the build-machine tools. Run it again after moving the vkQuake submodule.
#
#   1. every Vulkan shader, compiled to SPIR-V (the GPU's own language) by glslangValidator,
#      then turned into a C array by vkQuake's bintoc tool;
#   2. vkquake.pak (vkQuake's own menus, fonts and extra pictures), packed by mkpak and stored
#      compressed in a C array the same way.
#
# Needs: a C compiler (cc) and glslangValidator (Ubuntu: apt install glslang-tools; macOS: brew
# install glslang). The output goes to vkquake/src/main/cpp/generated/ and is committed.
set -eu
here=$(cd "$(dirname "$0")" && pwd)
vk=$(cd "$here/../../third_party/vkQuake" && pwd)
out="$here/../src/main/cpp/generated"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

cc -O2 -o "$tmp/bintoc" "$vk/Shaders/bintoc.c"
cc -O2 -o "$tmp/mkpak" "$vk/Misc/vq_pak/mkpak.c"

rm -rf "$out"
mkdir -p "$out/shaders"

# The shader list, copied from vkQuake's meson.build: source file, output name, extra options.
# Plain shaders keep their own name; those meson.build compiles for Vulkan 1.1 say so.
plain="alias.vert md5.vert basic.vert fte_particles.frag fte_particles_msaa.frag basic_alphatest.frag
basic_notex.frag draw_pic.frag draw_pic_alphatest.frag draw_pic_xbr.frag draw_pic_xbr_alphatest.frag
draw_pic_xbr.vert cs_tex_warp.comp indirect.comp indirect_clear.comp postprocess.frag scene_upscale.frag
ssao_composite.frag ssao_composite_debug.frag ssao_composite_msaa_debug.frag ssao_prepare.comp
ssao_prepare_msaa.comp ssao_evaluate.comp ssao_evaluate_fp16.comp ssao_mip.comp ssao_mip_fp16.comp
ssao_mip_msaa.comp ssao_mip_msaa_fp16.comp ssao_filter.comp ssao_filter_fp16.comp ssao_composite_msaa.frag
postprocess.vert showtris.frag showtris.vert md5_debug.vert sky_box.frag sky_cube.frag sky_cube.vert
sky_layer.frag sky_layer.vert world.vert ray_debug.comp mesh_interpolate.comp skinning.comp"

compile() { # source, name, options...
	src=$1; name=$2; shift 2
	glslangValidator -V --quiet "$@" -o "$tmp/$name.spv" "$vk/Shaders/$src"
	(cd "$tmp" && ./bintoc "$name.spv" "$(echo "$name" | tr . _)_spv" "$out/shaders/$name.c")
}

for s in $plain; do
	case $s in *sops*|*ssao_mip*|*_fp16*) compile "$s" "$s" --target-env vulkan1.1 ;; *) compile "$s" "$s" ;; esac
done

# Shaders compiled more than once with different switches (meson.build's shader_variants).
while read -r src name defs; do
	[ -n "$src" ] || continue
	compile "$src" "$name" $defs
done <<'LIST'
basic.frag basic.frag
basic.frag basic_oit.frag -DWBOIT=1
basic.frag basic_mboit_moment.frag -DMBOIT=1
basic.frag basic_mboit_composite.frag -DMBOIT=1 -DMBOIT_COMPOSITE=1
basic.frag basic_mboit_composite_msaa.frag -DMBOIT=1 -DMBOIT_COMPOSITE=1 -DMSAA=1
world.frag world.frag
world.frag world_oit.frag -DWBOIT=1
world.frag world_mboit_moment.frag -DMBOIT=1
world.frag world_mboit_composite.frag -DMBOIT=1 -DMBOIT_COMPOSITE=1
world.frag world_mboit_composite_msaa.frag -DMBOIT=1 -DMBOIT_COMPOSITE=1 -DMSAA=1
alias.frag alias.frag
alias.frag alias_alphatest.frag -DALIAS_ALPHA_TEST=1
alias.frag alias_oit.frag -DWBOIT=1
alias.frag alias_alphatest_oit.frag -DALIAS_ALPHA_TEST=1 -DWBOIT=1
alias.frag alias_mboit_moment.frag -DMBOIT=1
alias.frag alias_alphatest_mboit_moment.frag -DALIAS_ALPHA_TEST=1 -DMBOIT=1
alias.frag alias_mboit_composite.frag -DMBOIT=1 -DMBOIT_COMPOSITE=1
alias.frag alias_alphatest_mboit_composite.frag -DALIAS_ALPHA_TEST=1 -DMBOIT=1 -DMBOIT_COMPOSITE=1
alias.frag alias_mboit_composite_msaa.frag -DMBOIT=1 -DMBOIT_COMPOSITE=1 -DMSAA=1
alias.frag alias_alphatest_mboit_composite_msaa.frag -DALIAS_ALPHA_TEST=1 -DMBOIT=1 -DMBOIT_COMPOSITE=1 -DMSAA=1
alias.frag md5_mboit_composite.frag -DMBOIT=1 -DMBOIT_COMPOSITE=1 -DMBOIT_INPUT_SET=4
alias.frag md5_alphatest_mboit_composite.frag -DALIAS_ALPHA_TEST=1 -DMBOIT=1 -DMBOIT_COMPOSITE=1 -DMBOIT_INPUT_SET=4
alias.frag md5_mboit_composite_msaa.frag -DMBOIT=1 -DMBOIT_COMPOSITE=1 -DMSAA=1 -DMBOIT_INPUT_SET=4
alias.frag md5_alphatest_mboit_composite_msaa.frag -DALIAS_ALPHA_TEST=1 -DMBOIT=1 -DMBOIT_COMPOSITE=1 -DMSAA=1 -DMBOIT_INPUT_SET=4
md5.vert md5_8.vert -DEIGHT_WEIGHT_SKINNING
wboit_resolve.frag wboit_resolve.frag
wboit_resolve.frag wboit_resolve_msaa.frag -DMSAA=1
mboit_resolve.frag mboit_resolve.frag
mboit_resolve.frag mboit_resolve_msaa.frag -DMSAA=1
screen_effects.comp screen_effects_8bit.comp
screen_effects.comp screen_effects_10bit.comp -DUSE_10BIT=1
update_lightmap.comp update_lightmap_8bit.comp
update_lightmap.comp update_lightmap_8bit_rt.comp -DRAY_QUERIES=1
update_lightmap.comp update_lightmap_10bit.comp -DUSE_10BIT=1
update_lightmap.comp update_lightmap_10bit_rt.comp -DUSE_10BIT=1 -DRAY_QUERIES=1
skinning.comp skinning_8.comp -DEIGHT_WEIGHT_SKINNING
LIST

# vkquake.pak, compressed into embedded_pak.c (meson.build's run-mkpak and run-embed_vkquake_pak).
"$tmp/mkpak" "$tmp/vkquake.pak" "$vk/Misc/vq_pak" "$vk/Misc/vq_pak/vq_pak_contents.txt" "$tmp/vkquake.pak.d"
(cd "$tmp" && ./bintoc -c vkquake.pak vkquake.pak "$out/embedded_pak.c")

echo "Generated $(ls "$out/shaders" | wc -l) shaders and embedded_pak.c in $out"
