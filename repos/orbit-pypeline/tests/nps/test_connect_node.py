from orbit_pypeline.lib.nps.connect_node import main


def test_main(mocker):
    mock_post = mocker.patch('requests.post')
    options = {
        'ip_address': '10.10.10.10',
        'jenkins_url': 'http://example.com',
        'node_name': 'dummy_node',
        'jnlp_secret': '123456',
    }
    main(options)
    mock_post.assert_called_once_with(
        "http://10.10.10.10:9092/v1.0/execute",
        data='C:\\windows\\system32\\cmd.exe /c start C:\\Users\\Orbit\\Desktop\\connect-agent-to-jenkins.cmd http://example.com dummy_node 123456',
        proxies={'HTTP': None, 'HTTPS': None, 'http': None, 'https': None},
    )
