import lowerCase from 'lodash/lowerCase';
import startCase from 'lodash/startCase';
import { createElement, Fragment } from 'react';
import {
  DataColumn,
  InputDataColumn,
  InputTableColumn,
  InputVirtualColumn,
  SortMethod,
  TableColumn,
  VirtualColumn,
} from '../types';
import { differenceInMilliseconds, format, formatDistanceToNow, parseISO } from 'date-fns';
import { getDataColumns } from '../../../../redux/slices/tables/helpers';
import { LocalTime } from '../../../Utility/LocalTime';
import { versionSort } from '../../../../utilities/versionSort';

export class TableBuilder<T> {
  private columns: InputTableColumn<T>[] = [];

  /**
   * An integer data column
   *
   * @param column The input column specification
   * @returns `this` for chaining
   */
  INTEGER(column: InputDataColumn<T>) {
    this.columns.push({
      ...column,
      sort: (a: T, b: T) => Number(a[column.field]) - Number(b[column.field]),
    });
    return this;
  }

  /**
   * An boolean data column
   *
   * @param column The input column specification
   * @returns `this` for chaining
   */
  BOOLEAN(column: InputDataColumn<T>) {
    this.columns.push({
      render: (row: T) => (Boolean(row[column.field]) ? 'Yes' : 'No'),
      ...column,
      map: (row: T) => (Boolean(row[column.field]) ? 'Yes' : 'No'),
      sort: (a: T, b: T) => Number(a[column.field]) - Number(b[column.field]),
    });
    return this;
  }

  /**
   * A string data column
   *
   * @param column The input column specification
   * @returns `this` for chaining
   */
  STRING(column: InputDataColumn<T>) {
    this.columns.push({
      ...column,
      sort: (a, b) => String(a[column.field]).localeCompare(String(b[column.field])),
    });
    return this;
  }

  /**
   * A nullable string data column
   *
   * @param column The input column specification
   * @param placeholder What to show for `null` values
   * @returns `this` for chaining
   */
  NULLABLE_STRING(column: InputDataColumn<T>, placeholder: string = 'N/A') {
    this.columns.push({
      ...column,
      render: (row: T) => {
        if (row[column.field]) {
          return String(row[column.field]);
        } else {
          return createElement('em', null, placeholder);
        }
      },
      map: (row: T) => (row[column.field] ? String(row[column.field]) : placeholder),
      sort: (a: T, b: T) => {
        const left = a[column.field];
        const right = b[column.field];
        if (!left) {
          return 1;
        }
        if (!right) {
          return -1;
        }
        return String(left).localeCompare(String(right));
      },
    });
    return this;
  }

  /**
   * A string data column that represents a date
   *
   * @param column The input column specification
   * @returns `this` for chaining
   */
  DATE(column: InputDataColumn<T>) {
    this.columns.push({
      ...column,
      render: (row: T) => <LocalTime utc={String(row[column.field])} />,
      sort: (a: T, b: T) =>
        differenceInMilliseconds(
          parseISO(String(a[column.field])),
          parseISO(String(b[column.field])),
        ),
    });
    return this;
  }

  /**
   * A string data column that represents a date
   *
   * @param column The input column specification
   * @returns `this` for chaining
   */
  RELATIVE_DATE(column: InputDataColumn<T>) {
    this.columns.push({
      ...column,
      render: (row: T) => formatDistanceToNow(parseISO(String(row[column.field]))) + ' ago',
      title: (row: T) => format(parseISO(String(row[column.field])), 'PPP p'),
      sort: (a: T, b: T) =>
        differenceInMilliseconds(
          parseISO(String(a[column.field])),
          parseISO(String(b[column.field])),
        ),
    });
    return this;
  }

  /**
   * A string data column that represents a semver version
   *
   * @param column The input column specification
   * @returns `this` for chaining
   */
  VERSION(column: InputDataColumn<T>) {
    this.columns.push({
      ...column,
      sort: (a, b) => versionSort((row: T) => String(row[column.field]))(b, a),
    });
    return this;
  }

  /**
   * A virtual column that is not tied to a property of the displayed object.
   * Virtual columns have access to the underlying object to be able
   * to perform operations. For example, display a `delete` button
   * that dispatched a redux action when clicked.
   *
   * @param column The input column specification
   * @returns `this` for chaining
   */
  VIRTUAL(column: InputVirtualColumn<T>) {
    this.columns.push(column);
    return this;
  }

  /**
   * Returns a value for the `long` property of a column object.
   * This property can then be used when filtering the builds by a column.
   *
   * NOTE: not guaranteed to be unique, you may have to manually
   * resolve any conflicts by specifying the `long` property
   * in your table column definition.
   *
   * @param column The column for which to get the long name
   * @returns The long property value
   */
  protected getLongColumnName(column: InputDataColumn<T>) {
    const transform = (str: string) => lowerCase(str).split(' ').pop();
    if (column.long) {
      return column.long;
    } else if (column.field) {
      let long;
      if (column.human) {
        long = transform(column.human);
      } else {
        long = transform(column.field);
      }
      if (!long) {
        throw new Error('Failed to create long name for memory table column');
      }
      return long;
    } else {
      throw new Error('Cannot get long name for virtual column');
    }
  }

  /**
   * Adds a `short`, `long` and `human` property to each item in an array of column objects.
   * These properties can then be used when filtering the builds by a column.
   *
   * @returns The new array of columns
   */
  finalize() {
    const alphabet = 'abcdefghijklmnopqrstuvwxyz'.split('');
    return this.columns.reduce((accumulator, value) => {
      if (value.field !== undefined) {
        value = value as DataColumn<T>;
        // take all the available characters from the long column name
        const chars = value.human
          ? value.human.toLowerCase().split('')
          : value.field.toLowerCase().split('');
        // for long column names that are only a few characters in length,
        // by the time we get to them, it is possible that all their
        // characters already be used, so let's append the rest of the alphabet
        // to the array of available characters and call that our list of choices
        const choices = [...chars, ...alphabet.filter(letter => chars.indexOf(letter) === -1)];
        // grab all the characters that have already been used up to this point
        const used = getDataColumns(accumulator).map(s => s.short);
        // sort method for this column or no sorting if not specified
        const sort: SortMethod<T> = value.sort ? value.sort : () => 0;
        // add our modified column object to the accumulator
        accumulator.push({
          ...value,
          // the first unused character from the list of choices will be the short column name
          short: choices.find(choice => used.indexOf(choice) === -1) || '',
          long: this.getLongColumnName(value),
          header: value.header ? value.header : value.human ? value.human : startCase(value.field),
          human: value.human ? value.human : startCase(value.field),
          map: value.map ? value.map : (row, key) => String(row[key]),
          render: value.render ? value.render : (row, key) => String(row[key]),
          ascending: sort,
          descending: (a, b) => sort(b, a),
          title: value.title ? value.title : () => undefined,
          style: value.style ? value.style : {},
        });
      } else {
        value = value as VirtualColumn<T>;
        // not a data column, copy it over
        accumulator.push({
          ...value,
          header: value.header ? value.header : () => createElement(Fragment),
          title: () => undefined,
          style: value.style ? value.style : {},
          unless: Boolean(value.unless),
        });
      }
      return accumulator;
    }, [] as TableColumn<T>[]);
  }
}
