import { PayloadAction } from '@reduxjs/toolkit';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useState } from 'react';

export type ListItemProps<T, V> = {
  select: (item: T) => PayloadAction<T>;
  selected: (state: RootState) => V | undefined;
  item: T;
  label: string;
  value: V;
};

/**
 * The item to display within `List`
 *
 * @param props The component props
 * @param props.children The value to display in the item
 * @param props.select A callback that returns the redux action to dispatch when selecting an item
 * @param props.selected A redux selector that returns the selected value
 * @param props.value The item value
 */
export const ListItem = <T, V>({ select, selected, item, label, value }: ListItemProps<T, V>) => {
  const dispatch = useDispatch();
  const selectedValue = useAppSelector(selected);
  const [hovered, setHovered] = useState(false);
  let className = 'border-top border-gray';
  if (value === selectedValue) {
    className = 'text-white bg-primary';
  }
  if (hovered) {
    className += ' bg-opacity-25 bg-secondary';
  }
  return (
    <li
      className={className}
      style={{ cursor: 'pointer', padding: '10px 20px' }}
      onClick={() => dispatch(select(item))}
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
    >
      {label}
    </li>
  );
};
