export const help = {
  certificate: {
    name: (
      <div>
        <p>
          <strong>Name</strong>
        </p>
        <p>The name of the certificate.</p>
      </div>
    ),
    description: (
      <div>
        <p>
          <strong>Description</strong>
        </p>
        <p>The description of the certificate.</p>
      </div>
    ),
    hash: (
      <div>
        <p>
          <strong>Hash</strong>
        </p>
        <p>The hash of the certificate.</p>
      </div>
    ),
    expirationdate: (
      <div>
        <p>
          <strong>Expiration Date</strong>
        </p>
        <p>The expiration date of the certificate.</p>
        <p>
          Use <code>YYYY-MM-DD</code> format.
        </p>
      </div>
    ),
    selfsigned: (
      <div>
        <p>
          <strong>Self Signed</strong>
        </p>
        <p>Whether the certificate is self-signed.</p>
        <p>
          If <code>Yes</code>, the signature verification is skipped.
        </p>
      </div>
    ),
    publiccert: (
      <div>
        <p>
          <strong>Public Cert</strong>
        </p>
        <p>The file name of the public certificate.</p>
      </div>
    ),
    keycontainer: (
      <div>
        <p>
          <strong>Key Container</strong>
        </p>
        <p>The fortranix key container associated with this certificate.</p>
      </div>
    ),
    descriptionurl: (
      <div>
        <p>
          <strong>Description Url</strong>
        </p>
        <p>The description URL used in the certificate.</p>
      </div>
    ),
  },
  config: {
    name: (
      <div>
        <p>
          <strong>Name</strong>
        </p>
        <p>The name of the signing config.</p>
      </div>
    ),
    customcert: (
      <div>
        <p>
          <strong>Custom cert</strong>
        </p>
        <p>
          The <code>customCert</code> parameter as used in <code>pipeline-common</code>.
        </p>
      </div>
    ),
    certificate: (
      <div>
        <p>
          <strong>Certificate</strong>
        </p>
        <p>The certificate to use for this signing config.</p>
      </div>
    ),
    type: (
      <div>
        <p>
          <strong>Type</strong>
        </p>
        <p>The type to use for this signing config.</p>
      </div>
    ),
  },
  type: {
    name: (
      <div>
        <p>
          <strong>Name</strong>
        </p>
        <p>The name of the signing type.</p>
      </div>
    ),
    description: (
      <div>
        <p>
          <strong>Description</strong>
        </p>
        <p>The type to use for this signing config.</p>
      </div>
    ),
    hostedon: (
      <div>
        <p>
          <strong>Hosted on</strong>
        </p>
        <p>
          Whether this signing type is hosted on <code>windows</code>, <code>linux</code> or{' '}
          <code>osx</code>.
        </p>
      </div>
    ),
    service: (
      <div>
        <p>
          <strong>Service</strong>
        </p>
        <p>The service used by this signing type.</p>
      </div>
    ),
    filedifference: (
      <div>
        <p>
          <strong>Type</strong>
        </p>
        <p>Whether this signing type returns a binary diff or an entire file.</p>
      </div>
    ),
  },
  service: {
    name: (
      <div>
        <p>
          <strong>Name</strong>
        </p>
        <p>The name of the signing service.</p>
      </div>
    ),
    description: (
      <div>
        <p>
          <strong>Description</strong>
        </p>
        <p>The description of the signing service.</p>
      </div>
    ),
    url: (
      <div>
        <p>
          <strong>Url</strong>
        </p>
        <p>The URL of the signing service.</p>
      </div>
    ),
    cloud: (
      <div>
        <p>
          <strong>Is cloud</strong>
        </p>
        <p>Whether the signing service is hosted in the cloud or on prem.</p>
      </div>
    ),
  },
};
