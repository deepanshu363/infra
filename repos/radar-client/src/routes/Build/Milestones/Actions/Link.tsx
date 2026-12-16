import { Action } from '../../../../redux/slices/build/types';
import { ExternalLink } from '../../../Utility/ExternalLink';
import { Join } from '../../../Utility/Join';

type LinkProps = {
  build: Action['Build'];
};

export const Link = ({ build }: LinkProps) => {
  let buildNumber = String(build.Build);
  if (build.Package) {
    buildNumber += '.' + build.Package;
  }
  const link =
    '/' +
    [
      'Product',
      build.ProductShortName,
      'Builds',
      build.ComponentShortName,
      build.Version,
      build.Branch,
      buildNumber,
    ]
      .map(encodeURIComponent)
      .join('/') +
    '/';
  return (
    <ExternalLink icon href={link}>
      <Join glue={<> &raquo; </>}>
        {[build.ProductLongName, build.ComponentLongName, build.Version, buildNumber]}
      </Join>
    </ExternalLink>
  );
};
