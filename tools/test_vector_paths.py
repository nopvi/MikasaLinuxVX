import unittest
from vector_paths import normalize_path, points_path, rectangle_path

class VectorPathsTest(unittest.TestCase):
    def test_compact_arc_flags_and_coordinates(self):
        self.assertEqual('M 0 0 a .424 .424 0 0 0 -.11 .135', normalize_path('M0 0a.424.424 0 00-.11.135'))
        self.assertEqual('M 0 0 A 12 12 0 1 0 12 -12', normalize_path('M0 0A12 12 0 1012-12'))

    def test_implicit_move_repetition_is_a_line(self):
        self.assertEqual('m 1 2 l 3 4 z M 1e-3 -2e+2', normalize_path('m1,2 3,4zM1e-3-2e+2'))

    def test_polyline_pairs(self):
        self.assertEqual('M 4 17 L 10 11 L 4 5', points_path('4 17 10 11 4 5'))
        self.assertEqual('M 4 17 L 10 11 L 4 5 Z', points_path('4,17 10,11 4,5', True))

    def test_incomplete_commands_fail(self):
        for path in ('M4 L17 L10', 'M0 0 A1 1 0 2 0 3 4'):
            with self.assertRaises(ValueError): normalize_path(path)

    def test_rounded_rectangle_preserves_elliptical_corners(self):
        path = normalize_path(rectangle_path(dict(x=2, y=3, width=20, height=14, rx=2)))
        self.assertEqual(4, path.count('A 2.0 2.0 0 0 1'))
        self.assertTrue(path.startswith('M 4.0 3.0 H 20.0'))
        square = normalize_path(rectangle_path(dict(width=10, height=20)))
        self.assertEqual('M 0.0 0.0 H 10.0 V 20.0 H 0.0 Z', square)

if __name__ == '__main__':
    unittest.main()
