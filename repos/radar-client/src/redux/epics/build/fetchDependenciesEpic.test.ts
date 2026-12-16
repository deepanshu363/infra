import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_BUILD_DEPENDENCIES,
  FETCH_BUILD_DEPENDENCIES_FULFILLED,
  FETCH_BUILD_DEPENDENCIES_REJECTED,
} from '../../slices/build';
import { fetchDependenciesEpic } from './fetchDependenciesEpic';

ajaxGetEpicTester(
  { fetchDependenciesEpic },
  [
    {
      url: 'Bom/BuildDependencyTable?BuildRecordId=123',
      payload: 123,
    },
  ],
  FETCH_BUILD_DEPENDENCIES,
  FETCH_BUILD_DEPENDENCIES_FULFILLED,
  FETCH_BUILD_DEPENDENCIES_REJECTED,
  CANCEL,
  [
    {
      state: { build: { report: { data: { BuildRecordID: 123 } } } },
      mapped: 123,
    },
  ],
);
