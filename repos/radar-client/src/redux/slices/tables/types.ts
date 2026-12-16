import { PagerState } from '../../../routes/Common/Pager/types';

/**
 * The state for each table from the tables slice
 */
export type TableState = {
  id: string;
  sortColumn: string;
  sortAscending: boolean;
  filter: string;
  pager: PagerState;
};

/**
 * Wrapper type for the payload of the actions for the tables slice
 */
export type WithId<T> = {
  id: string;
  payload: T;
};

/**
 * The filter is parsed into this type.
 * `Columns` holds the filter predicates that should be matched
 * against specific columns when applying the filter to the data.
 * `All` holds the filter predicates that should be matched
 * to all columns when applying the filter to the data.
 */
export type ParsedQuery<T> = {
  All: string[];
  Columns: {
    [key in keyof T]?: string[];
  };
};
