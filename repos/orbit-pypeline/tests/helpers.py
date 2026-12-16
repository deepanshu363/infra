import argparse


def make_parser(command):
    parser = argparse.ArgumentParser()
    innerparsers = parser.add_subparsers()
    command.add_parser(innerparsers)
    return parser


def assert_callback(mocker, command, target, arr, obj):
    mock = mocker.patch(target)
    parser = make_parser(command)
    args = parser.parse_args(arr)
    func = args.func
    del args.func
    func(vars(args))
    mock.assert_called_once_with(obj)


def assert_get_url(mocker, command, url, payload = 'THE_PAYLOAD', dir="radar"):
    stdin_mock = mocker.patch('orbit_pypeline.lib.radar.common.stdin.get')
    stdin_mock.return_value.isatty.return_value = True
    mock = mocker.patch('orbit_pypeline.lib.' + dir + '.common.request.get')
    command.main(payload)
    mock.assert_called_once_with(url, payload)


def assert_post_url(mocker, command, url, payload = 'THE_PAYLOAD', dir="radar"):
    stdin_mock = mocker.patch('orbit_pypeline.lib.radar.common.stdin.get')
    stdin_mock.return_value.isatty.return_value = True
    mock = mocker.patch('orbit_pypeline.lib.' + dir + '.common.request.post')
    command.main(payload)
    mock.assert_called_once_with(url, payload)
