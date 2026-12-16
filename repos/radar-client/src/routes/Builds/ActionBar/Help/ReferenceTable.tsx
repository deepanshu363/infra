import { shallowEqual } from 'react-redux';
import { useAppSelector } from '../../../../hooks/useSelector';
import { ComparisonOperatorsReference } from './ComparisonOperatorsReference';

export const ReferenceTable = () => {
  const columns = useAppSelector(state => state.builds.columns, shallowEqual);
  return (
    <table className="table table-condensed table-striped">
      <thead>
        <tr>
          <th>Name</th>
          <th>Short name</th>
          <th>Operators</th>
        </tr>
      </thead>
      <tbody>
        {columns.map(c => (
          <tr key={c.Name}>
            <td>{c.Name}</td>
            <td>{c.ShortName}</td>
            <td>
              <ComparisonOperatorsReference key={c.Name} column={c} />
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  );
};
