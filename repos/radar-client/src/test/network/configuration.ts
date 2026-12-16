import { HttpResponse, http } from 'msw';
import { url } from '../url';
import { mock_configuration_groups, mock_configuration_values } from '../mocks/configuration';

export const configuration = [
  http.get(url('BuildConfiguration/GetValue'), () => HttpResponse.json('')),
  http.get(url('BuildConfiguration/GetValues'), () => HttpResponse.json(mock_configuration_values)),
  http.get(url('BuildConfiguration/GetValuesForGroup'), () =>
    HttpResponse.json({ RADAR_BANNER: '' }),
  ),
  http.get(url('BuildConfiguration/GetGroups'), () => HttpResponse.json(mock_configuration_groups)),
  http.post(url('buildconfiguration/addvaluetogroup'), () => HttpResponse.json('okay')),
  http.post(url('buildconfiguration/removevaluefromgroup'), () => HttpResponse.json('okay')),
  http.post(url('buildconfiguration/creategroup'), () => HttpResponse.json('okay')),
  http.post(url('buildconfiguration/createvalue'), () => HttpResponse.json('okay')),
  http.post(url('buildconfiguration/updategroup'), () => HttpResponse.json('okay')),
  http.post(url('buildconfiguration/updatevalue'), () => HttpResponse.json('okay')),
  http.post(url('buildconfiguration/deletegroup'), () => HttpResponse.json('okay')),
  http.post(url('buildconfiguration/deletevalue'), () => HttpResponse.json('okay')),
];
