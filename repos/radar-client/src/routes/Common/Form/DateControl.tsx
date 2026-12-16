import { ActionCreatorWithPayload } from '@reduxjs/toolkit';
import { format, isValid, parse } from 'date-fns';
import { DayPicker } from 'react-day-picker';
import { useDispatch } from 'react-redux';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';
import { WithLabel } from './WithLabel';

type DateControlProps = {
  set: ActionCreatorWithPayload<string>;
  selector: (state: RootState) => string;
  dateFormat: string;
};

export const DateControl = ({ set, selector, dateFormat }: DateControlProps) => {
  const dispatch = useDispatch();
  const value = useAppSelector(selector);
  const parsed = parse(value, dateFormat, new Date());
  const month = isValid(parsed) ? parsed : new Date();
  return (
    <WithLabel>
      <DayPicker
        mode="single"
        selected={parsed}
        onSelect={date => dispatch(set(format(date ?? 0, dateFormat)))}
        onMonthChange={date => dispatch(set(format(date, dateFormat)))}
        month={month}
        styles={{
          month: { flexGrow: 1 },
          table: { maxWidth: 'unset', width: '100%' },
          day: { margin: 'auto' },
        }}
        captionLayout="dropdown"
        required
      />
    </WithLabel>
  );
};
