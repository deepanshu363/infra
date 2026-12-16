from utils.proteto_thread import ProtetoThread
from utils.logger import Log
from time import sleep


def test_function(index):
    Log.info("In index {}".format(index))

    sleep(5)
    return index


if __name__ == "__main__":
    Log.info("Starting test")
    thread_list = []
    for i in range(0, 10):
        thread = ProtetoThread(target=test_function, name="Thread_{}".format(i), args=(i,))
        thread_list.append(thread)
        thread.start()

    for thread in thread_list:
        Log.info("Return value from thread {0} is {1}".format(thread.getName(), thread.join()))
