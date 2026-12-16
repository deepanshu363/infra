import { ReactNode } from 'react';
import { Mono } from '../../Utility/Mono';
import { ShowIf } from '../../Utility/Show';
import { WithHover } from '../../Utility/WithHover';
import { WIDTH } from '../../../styles/sizes';

type CellProps = {
  title: string;
  children: ReactNode;
  help?: ReactNode;
  className?: string;
};

export const Cell = ({ title, children, help, className }: CellProps) => (
  <div
    data-testid={title}
    className={className}
    style={{ minWidth: WIDTH.regular, flexBasis: '33%', flexGrow: 1 }}
  >
    <div style={{ padding: '7px 15px', display: 'flex' }}>
      <div style={{ fontWeight: 'bold' }}>
        <ShowIf value={Boolean(help)}>
          <WithHover style={{ width: 295, fontWeight: 'normal' }} triggerStyle={{ marginRight: 5 }}>
            {help}
          </WithHover>
        </ShowIf>
        {title}
      </div>
      <div style={{ flexGrow: 1, marginRight: 5 }}></div>
      <Mono style={{ maxWidth: '75%' }}>{children ?? '\u2013'}</Mono>
    </div>
  </div>
);
