import { AjaxEpicDependencies, AnyEpic } from '../helpers/types';
import { buildConfigurationEpics } from './configuration';
import { buildEpics } from './build';
import { buildNowEpics } from './buildNow';
import { buildsEpics } from './builds';
import { combineEpics, StateObservable } from 'redux-observable';
import { commonEpics } from './common';
import { dockerEpics } from './docker';
import { jobsEpics } from './jobs';
import { launchpadEpics } from './launchpad';
import { logsEpics } from './logs';
import { navigateEpic } from './navigateEpic';
import { navigationEpics } from './navigation';
import { notificationsEpics } from './notifications';
import { Observable } from 'rxjs';
import { openUrlEpic } from './openUrlEpic';
import { PayloadAction } from '@reduxjs/toolkit';
import { permissionsEpics } from './permissions';
import { productEpics } from './product';
import { productsEpics } from './products';
import { RootState } from '../store';
import { scriptsEpics } from './scripts';
import { serversEpics } from './servers';
import { signingEpics } from './signing';
import { toastEpics } from './toast';
import { triggersEpics } from './triggers';
import { userEpics } from './user';
import { vaultEpics } from './vault';
import { webhookEpics } from './webhook';

// Create an array of all epics
const epics: AnyEpic[] = [
  ...buildConfigurationEpics,
  ...buildEpics,
  ...buildNowEpics,
  ...buildsEpics,
  ...commonEpics,
  ...dockerEpics,
  ...jobsEpics,
  ...launchpadEpics,
  ...logsEpics,
  ...navigationEpics,
  ...notificationsEpics,
  ...toastEpics,
  ...permissionsEpics,
  ...productEpics,
  ...productsEpics,
  ...scriptsEpics,
  ...serversEpics,
  ...signingEpics,
  ...triggersEpics,
  ...userEpics,
  ...vaultEpics,
  ...webhookEpics,
  navigateEpic,
  openUrlEpic,
];

/** Combine epics into a single root epic */
export const rootEpic = (
  action$: Observable<PayloadAction>,
  state$: StateObservable<RootState>,
  dependencies: AjaxEpicDependencies,
) => combineEpics(...epics)(action$, state$, dependencies);
