"""The colours of PROJECT ARGENT. One letter each, so a face can be written down as text (see kit.Face.art).

Measured for the game: a side face is drawn at 0.6 or 0.8 of its texture, a top face at 1.0. The body stays below 235 so that a top
face in the sun keeps its edges, and above 210 so that an east face in the shade is still silver, not grey.
"""
HEX = {
    # white enamel: highlight, light, body, shade, edge, joint
    'a': 'F7F9FA', 'b': 'ECEFF1', 'c': 'E3E7EA', 'd': 'D3D9DE', 'e': 'BBC3CA', 'f': '98A2AC',
    # cut silver
    '1': 'CDD3D9', '2': 'AFB7C0', '3': '8D97A2', '4': '6C7681', '5': '515A65',
    # graphite: the functional parts and the inside of a machine
    'g': '454C56', 'h': '343A43', 'i': '272B32', 'j': '1B1E23', 'k': '111316',
    # copper, brass
    'C': 'F2BE98', 'D': 'DB9163', 'E': 'B66B42', 'F': '83482A',
    'Y': 'F6E3A8', 'B': 'DDBB66', 'N': 'B58E42', 'M': '7B5D2C',
    # oak
    'w': 'CFA673', 'x': 'B08452', 'y': '8D653C', 'z': '69482A',
    # heat, from a cold element to white hot
    'q': '3B2A2A', 'r': '7E2415', 's': 'C93B1C', 't': 'F26D2C', 'u': 'FFA648', 'v': 'FFDC92', 'V': 'FFF7E0',
    # water and coolant
    '6': '244C73', '7': '3677AF', '8': '5FA8DC', '9': 'AEDCF6',
    # cyan energy
    'l': '0F3F4D', 'm': '1B829B', 'n': '3CC7DD', 'o': 'A2F3F9',
    # violet matter
    'P': '33205A', 'Q': '6640A8', 'R': '9E70E6', 'S': 'DCC4FF',
    # green: chemistry, nuclear glow, the running lamp
    'G': '1E4A33', 'H': '2F8A55', 'I': '55C97F', 'J': 'BDF3CC',
    # signal: amber, red, hazard yellow
    'A': 'F4A93A', 'X': 'D8453A', 'x_': '000000', 'Z': 'F2CB3B',
    # olive of the nuclear branch
    'O': '9AA583', 'T': '76825F', 'U': '525D42', 'W': 'C4CCB0',
}
HEX.pop('x_')


def rgb(c):
    h = HEX[c] if len(c) == 1 else c.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))
