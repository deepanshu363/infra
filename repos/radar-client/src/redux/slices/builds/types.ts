import { PagerState } from '../../../routes/Common/Pager/types';

export type Location = {
  product: string;
  component: string;
  version?: string;
};

export type Column = {
  Name: string;
  ShortName?: string;
  Type: 'Int32' | 'DateTime' | 'String';
  DefaultSortColumn: boolean;
};

export type BuildsState = {
  location?: Location;
  builds?: any[];
  columns: Column[];
  count: number;
  fetching: boolean;
  error: string;
  sortColumn?: string;
  sortAscending: boolean;
  pager: PagerState;
  filter: string;
};

export type BuildsSearchCriteria = {
  Column?: string;
  Criteria: string;
};

export type BuildsRequest = {
  sortColumn?: string;
  sortAscending: boolean;
  skip: number;
  take: number;
  filters: any;
};

export type BuildsResponse = {
  Builds: any[];
  Columns: Column[];
  Count: number;
};
