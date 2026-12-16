import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_BUILD_VERDIR,
  FETCH_BUILD_VERDIR_FULFILLED,
  FETCH_BUILD_VERDIR_REJECTED,
} from '../../slices/build';
import { fetchVerdirEpic } from './fetchVerdirEpic';

ajaxGetEpicTester(
  { fetchVerdirEpic },
  [
    {
      url: 'VerDir/VerDirResults?BuildRecordId=123',
      payload: 123,
    },
  ],
  FETCH_BUILD_VERDIR,
  FETCH_BUILD_VERDIR_FULFILLED,
  FETCH_BUILD_VERDIR_REJECTED,
  CANCEL,
  [
    {
      state: { build: { report: { data: { BuildRecordID: 123 } } } },
      mapped: 123,
    },
  ],
  [
    {
      response: [
        { BuildRecordId: 123, FailureCount: 0, FailureList: [], FilesAnalyzed: 0, Status: 'OK' },
        { BuildRecordId: 456, FailureCount: 1, FailureList: [], FilesAnalyzed: 2, Status: 'KO' },
      ],
      mapped: {
        BuildRecordId: 123,
        FailureCount: 0,
        FailureList: [],
        FilesAnalyzed: 0,
        Status: 'OK',
      },
    },
  ],
);
