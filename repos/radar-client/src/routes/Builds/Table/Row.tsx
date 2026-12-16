import { Cell } from './Cell';
import { createBuildUrl } from '../../../utilities/build';
import { filterColumn } from '../../../utilities/builds';
import { shallowEqual } from 'react-redux';
import { useAppSelector } from '../../../hooks/useSelector';

type RowProps = {
  build: any;
};

export const Row = ({ build }: RowProps) => {
  const columns = useAppSelector(state => state.builds.columns, shallowEqual);
  const location = useAppSelector(state => state.builds.location, shallowEqual)!;
  return (
    <tr>
      {columns.filter(filterColumn(location)).map(column => {
        const value = build[column.Name];
        const url = createBuildUrl(
          location.component,
          build.ComponentVersion,
          build.Branch,
          build.Number,
        );
        return (
          <Cell key={`${build.Number}-${column.Name}`} column={column} value={value} url={url} />
        );
      })}
    </tr>
  );
};
