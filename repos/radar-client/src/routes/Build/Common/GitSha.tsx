import { Button, ButtonGroup } from 'react-bootstrap';
import { FaExternalLinkAlt } from 'react-icons/fa';
import { GitCommit } from '../../../redux/slices/build/types';
import { MdContentPaste } from 'react-icons/md';
import { Mono } from '../../Utility/Mono';
import { OPEN_URL } from '../../../redux/actions/url';
import { TOAST_INFO } from '../../../redux/slices/toast';
import { useDispatch } from 'react-redux';
import CopyToClipboard from 'react-copy-to-clipboard';

type GitShaProps = {
  commit: GitCommit | null;
};

export const GitSha = ({ commit }: GitShaProps) => {
  const dispatch = useDispatch();
  if (!commit) {
    return <em>N/A</em>;
  }
  return (
    <Mono>
      <ButtonGroup style={{ marginTop: -5, marginBottom: -4 }}>
        <Button
          variant="secondary"
          className="border-light"
          title="View commit details on GitHub"
          onClick={() => dispatch(OPEN_URL(commit.Url))}
          style={{ paddingTop: 4, paddingBottom: 4 }}
        >
          {commit.Hash.substring(0, 8)}
          <FaExternalLinkAlt style={{ marginLeft: 5 }} />
        </Button>
        <CopyToClipboard
          text={commit.Hash}
          onCopy={() => dispatch(TOAST_INFO({ title: 'Copied to clipboard!' }))}
        >
          <Button
            variant="secondary"
            className="border-light"
            title="Copy the full SHA of the commit"
            style={{ paddingTop: 4, paddingBottom: 4 }}
          >
            <MdContentPaste />
          </Button>
        </CopyToClipboard>
      </ButtonGroup>
    </Mono>
  );
};
