import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  CANCEL_FETCH_BUILDS,
  FETCH_BUILDS,
  FETCH_BUILDS_FULFILLED,
  FETCH_BUILDS_REJECTED,
} from '../../slices/builds';
import { fetchBuildsEpic } from './fetchBuildsEpic';
import { vi } from 'vitest';

vi.mock('../../slices/builds/helpers', () => ({
  parseFilter: vi.fn().mockImplementation(() => 'PARSED_FILTER'),
}));

ajaxPostEpicTester(
  { fetchBuildsEpic },
  [
    {
      url: 'build/GetBuildsForComponent',
      payload: { product: 'DUMMY', component: 'DUMMY' },
    },
    {
      url: 'build/GetBuildsForComponentVersion',
      payload: { product: 'DUMMY', component: 'DUMMY', version: 'DUMMY' },
    },
  ],
  FETCH_BUILDS,
  FETCH_BUILDS_FULFILLED,
  FETCH_BUILDS_REJECTED,
  CANCEL_FETCH_BUILDS,
  [
    {
      request: undefined,
      state: {
        builds: {
          location: {
            product: 'product',
            component: 'component',
            version: 'version',
          },
          sortColumn: 'sortColumn',
          sortAscending: false,
          pager: {
            number: 5,
            size: 10,
          },
          filters: 'filters',
        },
      },
      mapped: {
        product: 'product',
        component: 'component',
        version: 'version',
        sortColumn: 'sortColumn',
        sortAscending: false,
        skip: 50,
        take: 10,
        filters: 'PARSED_FILTER',
      },
    },
    {
      request: {
        product: 'product',
        component: 'component',
        version: 'version',
      },
      state: {
        builds: {
          sortColumn: 'sortColumn',
          sortAscending: false,
          pager: {
            number: 5,
            size: 10,
          },
          filters: 'filters',
        },
      },
      mapped: {
        product: 'product',
        component: 'component',
        version: 'version',
        sortColumn: 'sortColumn',
        sortAscending: false,
        skip: 50,
        take: 10,
        filters: 'PARSED_FILTER',
      },
    },
  ],
);
