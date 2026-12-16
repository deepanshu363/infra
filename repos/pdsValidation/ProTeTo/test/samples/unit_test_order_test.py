import unittest


def make_orderer():
    print("make_orderer")
    order = {}

    def ordered(f):
        order[f.__name__] = len(order)
        return f

    def compare(a, b):
        return [1, -1][order[a] < order[b]]

    return ordered, compare


ordered, compare = make_orderer()
unittest.defaultTestLoader.sortTestMethodsUsing = compare


class TestMyClass(unittest.TestCase):

    def setUp(self):
        print("setUp")

    @ordered
    def test_run_me_first(self):
        print("test_run_me_first")
        pass

    @ordered
    def test_do_this_second(self):
        print("test_do_this_second")
        pass

    @ordered
    def test_the_final_bits(self):
        print("test_the_final_bits")
        pass


if __name__ == '__main__':
    unittest.main()
