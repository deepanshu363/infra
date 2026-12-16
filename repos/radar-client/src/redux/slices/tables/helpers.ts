import {
  TableColumn,
  MemoryTableContextValues,
  DataColumn,
} from '../../../routes/Common/MemoryTable/types';
import { ParsedQuery, TableState } from './types';

/**
 * Filters a mixed list of columns to only data columns
 * @param columns A list of mixed data and virtual columns
 * @returns Only data columns
 */
export const getDataColumns = <T>(columns: TableColumn<T>[]): DataColumn<T>[] => {
  const result: DataColumn<T>[] = [];
  for (let i = 0; i < columns.length; i++) {
    const column = columns[i];
    if (column.field !== undefined) {
      result.push(column as DataColumn<T>);
    }
  }
  return result;
};

/**
 * Parses the filter text into an object that can be used
 * to filter the data set that is displayed as a table.
 *
 * @param config The table configuration
 * @param text The filter text to parse
 * @returns The parsed filter object
 */
export const parseFilter = <T>(config: DataColumn<T>[], text: string) => {
  const words = text
    .toLowerCase()
    .split(' ')
    .filter(w => w.length > 0);
  return words.reduce(
    (prev, next) => {
      const colonIndex = next.indexOf(':');
      if (colonIndex > -1) {
        const filterField = next.substring(0, colonIndex);
        const filterValue = next.substring(colonIndex + 1);
        const configItem = config.find(i => {
          return i.short === filterField || i.long === filterField;
        });
        if (configItem) {
          prev.Columns[configItem.field]!.push(filterValue);
        } else {
          prev.All.push(next);
        }
      } else {
        prev.All.push(next);
      }
      return prev;
    },
    config.reduce(
      (prev, next) => {
        prev.Columns[next.field] = [];
        return prev;
      },
      { All: [], Columns: {} } as ParsedQuery<T>,
    ),
  );
};

/**
 * Returns the string value for a cell in the table
 *
 * @param column The table column definition
 * @param row A row from the dataset
 * @returns The value of the specified column for the given row
 */
export const getCellValue = <T>(column: DataColumn<T>, row: T) =>
  column.map(row, column.field).toLowerCase();

/**
 * Filters a dataset given a table configuration and a parsed query
 *
 * @param config The table configuration
 * @param parsed The parsed filter text
 * @param data The data to filter
 * @returns The filtered data
 */
export const filter = <T>(config: DataColumn<T>[], parsed: ParsedQuery<T>, data: T[]) =>
  data
    .filter(row =>
      config.every(fieldConfig => {
        let fieldFilter = parsed.Columns[fieldConfig.field];
        if (!fieldFilter?.length) {
          return true;
        }
        let fieldData = getCellValue(fieldConfig, row);
        return fieldFilter.every(kw => fieldData.indexOf(kw) > -1);
      }),
    )
    .filter(row => {
      let keywords = parsed.All;
      if (!keywords?.length) {
        return true;
      }
      return keywords.every(kw => {
        return config.some(fieldConfig => {
          let fieldData = getCellValue(fieldConfig, row);
          return fieldData.indexOf(kw) > -1;
        });
      });
    });

/**
 * Returns true if there are some rows in the dataset after the filter is applied
 * @param data The data to count the rows for
 * @param state The redux state of the table
 * @param context The table context
 * @returns Whether there are some rows in the resulting data set
 */
export const some = <T>(data: T[], state: TableState, context: MemoryTableContextValues<T>) =>
  count(data, state, context) > 0;

/**
 * Returns the count of rows in the dataset after the filter is applied
 * @param data The data to count the rows for
 * @param state The redux state of the table
 * @param context The table context
 * @returns The count of rows in the resulting data set
 */
export const count = <T>(data: T[], state: TableState, context: MemoryTableContextValues<T>) => {
  if (!state || !data || !data.length) {
    return 0;
  }
  if (state.filter) {
    const columns = getDataColumns(context.columns);
    const parsed = parseFilter(columns, state.filter);
    return filter(columns, parsed, data).length;
  } else {
    return data.length;
  }
};

/**
 * Applies the all the required table operations to a dataset
 * @param data The data to apply the operations to
 * @param state The redux state of the table operations to be applied
 * @param context The table context
 * @returns The resulting data set
 */
export const apply = <T>(data: T[], state: TableState, context: MemoryTableContextValues<T>) => {
  if (!state) {
    return [];
  }
  const columns = getDataColumns(context.columns);
  if (state.filter) {
    const parsed = parseFilter(columns, state.filter);
    data = filter(columns, parsed, data);
  }
  const sortColumn = columns.find(column => column.field === state.sortColumn);
  if (sortColumn) {
    if (state.sortAscending) {
      data = [...data].sort(sortColumn.ascending);
    } else {
      data = [...data].sort(sortColumn.descending);
    }
  }
  data = data.slice(
    state.pager.number * state.pager.size,
    state.pager.number * state.pager.size + state.pager.size,
  );
  return data;
};
