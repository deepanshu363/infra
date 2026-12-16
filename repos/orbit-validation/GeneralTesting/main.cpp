
int process_data(int a, int b) {
    int result = 0;
    if (a > 0) {
        result += a;
        if (b > 0) {
            result += b;
        } else {
            result -= b;
        }
    } else {
        result -= a;
        if (b == 0) {
            result = 0;
        }
    }
    return result;
}

int ignored_function(int x) {
    if (x == 42) {
        return 1;
    }
    return 0;
}

int main() {
    process_data(5, 5);
    process_data(-5, 5);
    return 0;
}
