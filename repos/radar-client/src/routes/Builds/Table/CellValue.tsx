import { Column } from '../../../redux/slices/builds/types';
import { LocalTime } from '../../Utility/LocalTime';

export type CellValueProps = {
  column: Column;
  value: any;
};

export const CellValue = ({ column, value }: CellValueProps) => {
  if (column.Type === 'DateTime') {
    return <LocalTime utc={value} formats={['yyyy/MM/dd', 'HH:mm']} />;
  } else {
    return value;
  }
};
