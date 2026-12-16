import { combineEpics } from 'redux-observable';
import { ActionWithoutPayloadParameter } from '../../../test/epicTestCreators';
import { EpicTest, epicTester } from '../../../test/epicTester';
import {
  DESTROY_SERVER_FULFILLED,
  FETCH_SERVER_BY_PRODUCT,
  PROVISION_SERVER_FULFILLED,
  REBOOT_SERVER_FULFILLED,
  RECONFIGURE_SERVER_FULFILLED,
} from '../../slices/servers';
import { reloadEpics } from './reloadEpics';

const createServerReloadTests = (from: ActionWithoutPayloadParameter): EpicTest[] => {
  const name = Object.keys(from)[0];
  return [
    {
      name: `map from ${name} to FETCH_SERVER_BY_PRODUCT if product is set`,
      hot: ['a', { a: from[name]() }],
      output: ['a', { a: FETCH_SERVER_BY_PRODUCT(123) }],
      state: { product: { id: 123 } },
    },
    {
      name: `not map from ${name} if product is not set`,
      hot: ['a', { a: from[name]() }],
      output: [''],
      state: { product: { id: 0 } },
    },
  ];
};

const reloadEpic = combineEpics(...reloadEpics);

epicTester({ reloadEpic }, [
  ...createServerReloadTests({ DESTROY_SERVER_FULFILLED }),
  ...createServerReloadTests({ PROVISION_SERVER_FULFILLED }),
  ...createServerReloadTests({ REBOOT_SERVER_FULFILLED }),
  ...createServerReloadTests({ RECONFIGURE_SERVER_FULFILLED }),
]);
