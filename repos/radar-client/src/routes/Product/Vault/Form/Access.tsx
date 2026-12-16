import { ExternalLink } from '../../../Utility/ExternalLink';
import { Message } from '../../../Common/Message';
import { ReactNode } from 'react';
import { useAppSelector } from '../../../../hooks/useSelector';

/**
 * Displays the access instructions for pre-configured
 * credentials in the edit credential modal.
 */
export const Access = () => {
  const access = useAppSelector(
    state =>
      !state.vault.credential.Custom &&
      state.vault.data.find(t => t.Id === state.vault.credential.Id)?.Access,
  );
  if (!access) {
    return null;
  }
  const formatted = access.split(/[\r\n]+/).map((line, index) => {
    const parts = line
      .split(/\s+/)
      .map((part, index) => {
        if (/^https:\/\//.test(part)) {
          return <ExternalLink key={index} href={part} />;
        } else {
          return part;
        }
      })
      .reduce((prev, next) => {
        return prev.concat([' ', next]);
      }, [] as ReactNode[]);
    return <div key={index}>{parts}</div>;
  });

  return (
    <Message variant="info" style={{ marginTop: 15, marginBottom: 0 }}>
      <p>
        <strong>For access:</strong>
      </p>
      {formatted}
    </Message>
  );
};
