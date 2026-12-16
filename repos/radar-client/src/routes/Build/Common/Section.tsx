import { ReactNode } from 'react';
import { WithHover } from '../../Utility/WithHover';
import { WIDTH } from '../../../styles/sizes';

type SectionProps = {
  children: ReactNode;
  help?: ReactNode;
  title: string;
};

export const Section = ({ children, help, title }: SectionProps) => (
  <div
    style={{
      minWidth: WIDTH.regular,
      flexGrow: 1,
      width: '50%',
      borderTop: '1px solid rgba(127,127,127,0.3)',
      paddingTop: 15,
    }}
  >
    <h1 style={{ fontSize: 20, marginLeft: 15, marginTop: 0 }}>
      <WithHover triggerStyle={{ marginRight: 5 }}>{help}</WithHover>
      {title}
    </h1>
    <div>{children}</div>
  </div>
);
