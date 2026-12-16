import { destroyServerEpic } from './destroyServerEpic';
import { destroyServersEpic } from './destroyServersEpic';
import { fetchServerEpic } from './fetchServerEpic';
import { fetchServerByProductEpic } from './fetchServerByProductEpic';
import { fetchServersEpic } from './fetchServersEpic';
import { fetchTemplatesEpic } from './fetchTemplatesEpic';
import { toastEpics } from './toastEpics';
import { provisionServerEpic } from './provisionServerEpic';
import { provisionServersEpic } from './provisionServersEpic';
import { rebootServerEpic } from './rebootServerEpic';
import { rebootServersEpic } from './rebootServersEpic';
import { reconfigureServerEpic } from './reconfigureServerEpic';
import { reconfigureServersEpic } from './reconfigureServersEpic';
import { reloadEpics } from './reloadEpics';

export const serversEpics = [
  destroyServerEpic,
  destroyServersEpic,
  fetchServerEpic,
  fetchServerByProductEpic,
  fetchServersEpic,
  fetchTemplatesEpic,
  provisionServerEpic,
  provisionServersEpic,
  rebootServerEpic,
  rebootServersEpic,
  reconfigureServerEpic,
  reconfigureServersEpic,
  ...reloadEpics,
  ...toastEpics,
];
