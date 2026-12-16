import { HttpResponse, http } from 'msw';
import { mock_scripts, mock_servers_data, mock_templates } from '../mocks/servers';
import { url } from '../url';

export const servers = [
  http.get(url('product/servers'), () => HttpResponse.json(mock_servers_data)),
  http.get(url('product/server'), ({ request }) => {
    const url = new URL(request.url);
    const id = Number(url.searchParams.get('productId'));
    const server = mock_servers_data.find(s => s.ProductId == id);
    return HttpResponse.json(server, { status: server ? 200 : 404 });
  }),
  http.get(url('provisioning/server'), ({ request }) => {
    const url = new URL(request.url);
    const id = Number(url.searchParams.get('serverId'));
    const server = mock_servers_data.find(s => s.ServerId == id);
    return HttpResponse.json(server, { status: server ? 200 : 404 });
  }),
  http.get(url('server/getscripts'), () => HttpResponse.json(mock_scripts)),
  http.get(url('provisioning/templates'), () => HttpResponse.json(mock_templates)),
  http.post(url('server/bulkrunscript'), () =>
    HttpResponse.json([
      {
        productId: 1,
        error: null,
        result: 'Successfully executed script.',
      },
      {
        productId: 2,
        error: 'Failed to execute script',
        result: null,
      },
    ]),
  ),
  http.post(url('provisioning/bulkdestroy'), () => HttpResponse.json('okay')),
  http.post(url('provisioning/bulkprovision'), () => HttpResponse.json('okay')),
  http.post(url('provisioning/bulkreboot'), () => HttpResponse.json('okay')),
  http.post(url('provisioning/bulkreconfigure'), () => HttpResponse.json('okay')),
  http.post(url('provisioning/destroy'), () => HttpResponse.json('okay')),
  http.post(url('provisioning/provision'), () => HttpResponse.json('okay')),
  http.post(url('provisioning/reboot'), () => HttpResponse.json('okay')),
  http.post(url('provisioning/reconfigure'), () => HttpResponse.json('okay')),
];
