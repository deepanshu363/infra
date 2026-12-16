import { KeyValuePair } from '../../../types/kvp';
import { ReactNode } from 'react';

type HelpTableProps = {
  children: KeyValuePair<string, ReactNode>[];
};

export const HelpTable = ({ children }: HelpTableProps) => (
  <table>
    <tbody>
      {children.map(child => (
        <tr key={child.Key}>
          <td style={{ padding: 3, verticalAlign: 'top' }}>
            <code style={{ whiteSpace: 'nowrap' }}>{child.Key}</code>
          </td>
          <td style={{ padding: 3, verticalAlign: 'top' }}>{child.Value}</td>
        </tr>
      ))}
    </tbody>
  </table>
);
