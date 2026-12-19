"""Expand SVG's compact number/arc-flag syntax for Android's PathParser."""
import re

NUMBER = re.compile(r'[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?')
COUNTS = dict(M=2, L=2, H=1, V=1, C=6, S=4, Q=4, T=2, A=7)

def normalize_path(data):
    position = 0
    command = None
    result = []
    while position < len(data):
        while position < len(data) and (data[position].isspace() or data[position] == ','):
            position += 1
        if position == len(data):
            break
        if data[position].isalpha():
            command = data[position]
            position += 1
            if command.upper() == 'Z':
                result.append(command)
                command = None
                continue
        if command is None or command.upper() not in COUNTS:
            raise ValueError(f'Invalid SVG command at {position}: {data}')
        values = []
        for index in range(COUNTS[command.upper()]):
            while position < len(data) and (data[position].isspace() or data[position] == ','):
                position += 1
            if command.upper() == 'A' and index in (3, 4):
                if position >= len(data) or data[position] not in '01':
                    raise ValueError(f'Invalid arc flag at {position}')
                value = data[position]
                position += 1
            else:
                match = NUMBER.match(data, position)
                if not match:
                    raise ValueError(f'Invalid SVG coordinate at {position}: {data}')
                value = match.group()
                position = match.end()
            values.append(value)
        result.append(command + ' ' + ' '.join(values))
        if command == 'M':
            command = 'L'
        elif command == 'm':
            command = 'l'
    return ' '.join(result)

def points_path(points, closed=False):
    values = NUMBER.findall(points)
    if len(values) < 4 or len(values) % 2:
        raise ValueError('SVG points must contain coordinate pairs')
    path = 'M ' + ' '.join(values[:2])
    path += ''.join(' L ' + ' '.join(values[i:i + 2]) for i in range(2, len(values), 2))
    return path + (' Z' if closed else '')

def rectangle_path(attributes):
    x, y, w, h = (float(attributes.get(key, 0)) for key in ('x', 'y', 'width', 'height'))
    rx = float(attributes.get('rx', attributes.get('ry', 0)))
    ry = float(attributes.get('ry', attributes.get('rx', 0)))
    rx, ry = min(max(0, rx), w / 2), min(max(0, ry), h / 2)
    if rx == 0 or ry == 0:
        return f'M{x},{y} H{x+w} V{y+h} H{x} Z'
    return (f'M{x+rx},{y} H{x+w-rx} A{rx},{ry} 0 0 1 {x+w},{y+ry} '
            f'V{y+h-ry} A{rx},{ry} 0 0 1 {x+w-rx},{y+h} '
            f'H{x+rx} A{rx},{ry} 0 0 1 {x},{y+h-ry} '
            f'V{y+ry} A{rx},{ry} 0 0 1 {x+rx},{y} Z')
