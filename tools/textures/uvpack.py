"""Dev helper: shelf-pack box-UV rectangles for a model.

Usage: python3 tools/textures/uvpack.py <texWidth> <texHeight> name:w,h,d [name:w,h,d ...]

Prints "name u v" for each cube. A box-UV cube of size (w,h,d) occupies a
(2d+2w) x (d+h) rectangle in the texture. The result is pasted into the
model's createBodyLayer(); generate_all.py then reads the numbers back from
the Java source, so the Java model stays the single source of truth.
"""
import sys


def box_uv_size(w, h, d):
    return 2 * d + 2 * w, d + h


def pack(tex_w, tex_h, cubes, pad=0):
    items = []
    for name, (w, h, d) in cubes:
        rw, rh = box_uv_size(w, h, d)
        items.append((name, rw + pad, rh + pad))
    order = sorted(items, key=lambda it: (-it[2], -it[1]))
    placed = {}
    shelves = []  # [y, height, x_cursor]
    y_cursor = 0
    for name, rw, rh in order:
        for shelf in shelves:
            if shelf[2] + rw <= tex_w and rh <= shelf[1]:
                placed[name] = (shelf[2], shelf[0])
                shelf[2] += rw
                break
        else:
            if y_cursor + rh > tex_h or rw > tex_w:
                raise SystemExit(f"does not fit: {name} {rw}x{rh}")
            shelves.append([y_cursor, rh, rw])
            placed[name] = (0, y_cursor)
            y_cursor += rh
    return [(name, placed[name]) for name, _ in cubes]


def main(argv):
    tw, th = int(argv[1]), int(argv[2])
    cubes = []
    for arg in argv[3:]:
        name, dims = arg.split(":")
        w, h, d = (int(v) for v in dims.split(","))
        cubes.append((name, (w, h, d)))
    for name, (u, v) in pack(tw, th, cubes):
        print(f"{name} {u} {v}")


if __name__ == "__main__":
    main(sys.argv)
