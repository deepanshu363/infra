import { Clear } from './Clear';
import { Filter } from './Filter';
import { FormGroup } from 'react-bootstrap';
import { Help } from './Help';
import { ReactNode } from 'react';
import { WithHelp } from './WithHelp';

type ActionBarProps = {
  actions?: ReactNode[];
};

/**
 * Displays the custom table actions alongside the filter control and the help button.
 *
 * @param props The component props
 * @param props.actions Any optional custom actions to display
 */
export const ActionBar = ({ actions }: ActionBarProps) => {
  return (
    <div style={{ display: 'flex', margin: 15 }}>
      {actions?.map((action, i) => <div key={i}>{action}</div>)}
      <div style={{ flexGrow: 1 }}>
        <FormGroup style={{ margin: 0 }}>
          <WithHelp>
            <Clear />
            <Filter />
            <Help />
          </WithHelp>
        </FormGroup>
      </div>
    </div>
  );
};
