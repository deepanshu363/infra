import { ActionBar } from './ActionBar';
import { AnyAction } from '@reduxjs/toolkit';
import { Broadcaster } from './Broadcaster';
import { HorizontallyScrollable } from '../HorizontallyScrollable';
import { INIT } from '../../../redux/slices/tables';
import { MemoryTableBody } from './MemoryTableBody';
import { MemoryTableContext } from './MemoryTableContext';
import { MemoryTableHead } from './MemoryTableHead';
import { MemoryTablePager } from './MemoryTablePager';
import { MemoryTableSelectors } from './types';
import { ReactNode, useEffect } from 'react';
import { Reload } from './Reload';
import { Table } from 'react-bootstrap';
import { TableBuilder } from './columns';
import { useDispatch } from 'react-redux';
import { WithDelay } from '../../Utility/WithDelay';
import { WithChildrenProps } from '../../Utility/WithChildrenProps';
import { WithEmptyTable } from './WithEmptyTable';
import { WithTableLoading } from './WithTableLoading';

export type MemoryTableProps<T> = {
  actions?: ReactNode[];
  columns: (builder: TableBuilder<T>) => TableBuilder<T>;
  fetch?: AnyAction;
  head?: ({ children }: WithChildrenProps) => JSX.Element;
  help: boolean;
  id: string;
  onChange?: (values: T[]) => void;
  selectors: MemoryTableSelectors<T>;
};

/**
 * Displays a table that is populated from data that is loaded into memory in its entirety.
 *
 * @param props The component props
 * @param props.actions Any optional custom actions to be displayed in the `ActionBar`
 * @param props.columns A function that provides the specification for
 *                      the table columns, given a `TableBuilder` object
 * @param props.fetch The redux action dispatched to fetch the data for the table
 * @param props.help Whether to display the help for the filter
 * @param props.id The table id. Use a meaningful word or two.
 *                 Displayed when fetching data and in the filter
 * @param props.selectors The redux selectors use to collect table data and its error/fetching state
 */
export const MemoryTable = <T,>({
  actions,
  columns,
  fetch,
  head,
  help,
  id,
  onChange,
  selectors,
}: MemoryTableProps<T>) => {
  const dispatch = useDispatch();
  const builder = columns(new TableBuilder<T>());
  const finalColumns = builder.finalize();
  const sortColumn = finalColumns.filter(c => c.field)[0]?.field;
  if (!sortColumn) {
    throw new Error('Invalid configuration for MemoryTable, no default column found');
  }
  if (!head) {
    head = ({ children }) => <>{children}</>;
  }
  useEffect(() => {
    dispatch(INIT({ id, payload: sortColumn }));
    if (fetch) {
      dispatch(fetch);
    }
  }, [dispatch, fetch, id, sortColumn]);
  return (
    <WithDelay>
      <MemoryTableContext.Provider
        value={{ fetch, help, head, id, selectors, columns: finalColumns }}
      >
        <Broadcaster onChange={onChange} />
        <Reload />
        <WithTableLoading>
          <ActionBar actions={actions} />
          <WithEmptyTable>
            <HorizontallyScrollable style={{ marginBottom: 15 }}>
              <Table hover striped style={{ marginBottom: 0 }}>
                <MemoryTableHead />
                <MemoryTableBody />
              </Table>
            </HorizontallyScrollable>
            <MemoryTablePager />
          </WithEmptyTable>
        </WithTableLoading>
      </MemoryTableContext.Provider>
    </WithDelay>
  );
};
