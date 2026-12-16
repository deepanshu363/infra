import { apply, getDataColumns } from '../../../redux/slices/tables/helpers';
import { arrayEqualByProps } from '../../../utilities/comparators';
import { useEffect } from 'react';
import { useTableContext } from './hooks/useTableContext';
import { useTableData } from './hooks/useTableData';

type BroadcasterProps<T> = {
  onChange?: (values: T[]) => void;
};

/**
 * Invokes the provided callback when the displayed rows change.
 */
export const Broadcaster = <T,>({ onChange }: BroadcasterProps<T>) => {
  const { columns } = useTableContext();
  const rows = useTableData<T, T[]>(
    apply,
    arrayEqualByProps<T>(getDataColumns<T>(columns).map(c => c.field)),
  );
  const serialized = JSON.stringify(
    rows.map(row => getDataColumns<T>(columns).map(c => row[c.field])),
  );
  useEffect(() => {
    if (onChange) {
      onChange(rows);
    }
  }, [serialized]);
  return null;
};
