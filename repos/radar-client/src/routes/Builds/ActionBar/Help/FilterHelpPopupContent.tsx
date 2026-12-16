import { ComparisonOperatorsHelp } from './ComparisonOperatorsHelp';
import { MdSearch } from 'react-icons/md';

export const FilterHelpPopupContent = () => (
  <div
    style={{
      padding: '5px 10px',
      textAlign: 'left',
      fontSize: 14,
      whiteSpace: 'normal',
    }}
  >
    <MdSearch className="text-primary" style={{ float: 'right', fontSize: '28px' }} />
    <p>Type any keyword to search in every column</p>
    <p>The search is case-insensitive</p>
    <p>Logical operators are available</p>
    <ul style={{ listStyle: 'none' }}>
      <li>
        AND&nbsp;<code>&nbsp;</code>
      </li>
      <li>
        OR&nbsp;<code>,</code>
      </li>
      <li>
        NOT&nbsp;<code>!</code>
      </li>
    </ul>
    <p>Comparison operators are available</p>
    <ComparisonOperatorsHelp />
    <p>The search will run faster if a column is specified!</p>
    <strong>Click to learn more!</strong>
  </div>
);
