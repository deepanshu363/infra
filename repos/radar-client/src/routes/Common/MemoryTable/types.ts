import { AnyAction } from '@reduxjs/toolkit';
import { CSSProperties, ReactNode } from 'react';
import { RootState } from '../../../redux/store';
import { WithChildrenProps } from '../../Utility/WithChildrenProps';

/**
 * The values provided by the `MemoryTableContext` custom React context
 */
export type MemoryTableContextValues<T> = {
  fetch?: AnyAction;
  head: ({ children }: WithChildrenProps) => JSX.Element;
  help: boolean;
  id: string;
  selectors: MemoryTableSelectors<T>;
  columns: TableColumn<T>[];
};

/**
 * Redux selectors for the table data
 */
export type MemoryTableSelectors<T> = {
  data: (state: RootState) => T[];
  error: (state: RootState) => string;
  fetching: (state: RootState) => boolean;
};

/**
 * A standard signature for a sort method
 */
export type SortMethod<T> = (a: T, b: T) => number;

/**
 * An input object for a data column specification.
 * Only the `field` property is mandatory.
 *
 * After this object is processed by `TableBuilder.finalize()`,
 * it becomes a `DataColumn` where most properties
 * are filled in by default values and are mandatory.
 */
export type InputDataColumn<T> = {
  field: keyof T & string;
  header?: string;
  human?: string;
  long?: string;
  sort?: SortMethod<T>;
  render?: (row: T, key: keyof T & string) => ReactNode;
  map?: (row: T, key: keyof T & string) => string;
  title?: (row: T, key: keyof T & string) => string | undefined;
  style?: CSSProperties;
  action?: (row: T) => AnyAction;
};

/**
 * An input object for a virtual column specification.
 * Only the `render` property is mandatory.
 *
 * After this object is processed by `TableBuilder.finalize()`,
 * it becomes a `VirtualColumn` where most properties
 * are filled in by default values and are mandatory.
 */
export type InputVirtualColumn<T> = {
  field?: undefined;
  header?: () => ReactNode;
  render: (row: T) => ReactNode;
  style?: CSSProperties;
  action?: (row: T) => AnyAction;
  unless?: boolean;
};

/**
 * Any input column specification, either data or virtual.
 */
export type InputTableColumn<T> = InputDataColumn<T> | InputVirtualColumn<T>;

/**
 * An object for a data column specification.
 */
export type DataColumn<T> = {
  field: keyof T & string;
  header: string;
  human: string;
  long: string;
  short: string;
  ascending: SortMethod<T>;
  descending: SortMethod<T>;
  render: (row: T, key: keyof T & string) => ReactNode;
  map: (row: T, key: keyof T & string) => string;
  title: (row: T, key: keyof T & string) => string | undefined;
  style: CSSProperties;
  action?: (row: T) => AnyAction;
};

/**
 * An object for a virtual column specification.
 */
export type VirtualColumn<T> = {
  field?: undefined;
  header: () => ReactNode;
  render: (row: T) => ReactNode;
  style: CSSProperties;
  action?: (row: T) => AnyAction;
  title: () => undefined;
  unless: boolean;
};

/**
 * Any column specification, either data or virtual.
 */
export type TableColumn<T> = DataColumn<T> | VirtualColumn<T>;
