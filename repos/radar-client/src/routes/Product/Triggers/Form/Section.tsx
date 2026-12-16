import { ReactNode } from 'react';
import { WithHover } from '../../../Utility/WithHover';

type SectionProps = {
  name: string;
  help: ReactNode;
  children: ReactNode;
  direction?: 'up' | 'down';
};

/**
 * Displays a section in the edit trigger modal
 *
 * @param props The component props
 * @param props.name The name of the section
 * @param props.help The content of the help popup
 * @param props.children The children elements to wrap
 * @param props.direction Whether to place the help popup above or below the section name
 */
export const Section = ({ name, help, direction = 'down', children }: SectionProps) => (
  <section style={{ marginTop: 15 }}>
    <h1 style={{ fontSize: 18 }}>
      <WithHover
        style={{
          top: direction === 'up' ? undefined : 22,
          bottom: direction === 'up' ? 22 : undefined,
        }}
        triggerStyle={{ marginRight: 5 }}
      >
        {help}
      </WithHover>
      {name}
    </h1>
    {children}
  </section>
);
