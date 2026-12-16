import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_BUILD_GRAPH,
  FETCH_BUILD_GRAPH_FULFILLED,
  FETCH_BUILD_GRAPH_REJECTED,
} from '../../slices/build';
import { fetchGraphEpic } from './fetchGraphEpic';

ajaxGetEpicTester(
  { fetchGraphEpic },
  [
    {
      url: 'bom/BuildDependencyGraph?buildRecordId=123&depth=1',
      payload: {
        id: 123,
        depth: 1,
      },
    },
  ],
  FETCH_BUILD_GRAPH,
  FETCH_BUILD_GRAPH_FULFILLED,
  FETCH_BUILD_GRAPH_REJECTED,
  CANCEL,
  [
    {
      state: {
        build: {
          report: { data: { BuildRecordID: 123 } },
          graph: { depth: 1 },
        },
      },
      mapped: {
        id: 123,
        depth: 1,
      },
    },
  ],
);
