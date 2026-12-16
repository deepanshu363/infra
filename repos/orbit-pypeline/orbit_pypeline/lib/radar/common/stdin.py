import sys

# This only exists so that we can mock STDIN in unit tests
def get():
    return sys.stdin
