from orbit_pypeline.lib.http.helpers import parse_request_options, execute_request, write_response


def add_parser(subparsers):
    parser = subparsers.add_parser('http')
    parser.set_defaults(func=main)
    parser.add_argument(
        '-i',
        '--request-file',
        required=True,
        help="The path to the request file"
    )
    parser.add_argument(
        '-o',
        '--response-file',
        required=True,
        help="The path to the response file"
    )


def main(options):
    request = parse_request_options(options["request_file"])
    response = execute_request(request)
    write_response(response, options["response_file"])
