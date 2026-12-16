import { InputGroup } from 'react-bootstrap';
import { useTableContext } from './hooks/useTableContext';
import { WithHover } from '../../Utility/WithHover';
import { getDataColumns } from '../../../redux/slices/tables/helpers';

/**
 * Displays a help button that, when hovered, shows what
 * the filter settings and shortcuts are.
 *
 * Does nothing when the `help` property is set to `false`
 * in the `MemoryTable` component.
 */
export const Help = () => {
  const { help, columns } = useTableContext();
  if (!help) {
    return null;
  }
  return (
    <InputGroup.Text style={{ padding: 0 }}>
      <WithHover
        style={{
          left: undefined,
          right: 40,
          top: 45,
          width: 490,
          textAlign: 'left',
          whiteSpace: 'normal',
        }}
        triggerStyle={{ padding: '0 12px', cursor: 'help' }}
      >
        <p>Type any keyword to filter the entire table.</p>
        {getDataColumns(columns).map(f => (
          <p key={f.field}>
            Prefix the keyword with <code>{f.short}:</code> or <code>{f.long}:</code> to filter by{' '}
            <b>{f.human}</b> only.
          </p>
        ))}
      </WithHover>
    </InputGroup.Text>
  );
};
