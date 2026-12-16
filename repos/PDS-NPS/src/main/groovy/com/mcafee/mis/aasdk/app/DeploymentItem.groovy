package com.mcafee.mis.aasdk.app

import groovy.transform.ToString

/**
 * Container class for items listed by machines in the json for deployment
 */
@ToString
class DeploymentItem {
    public String ArtifactId = null
    int CDAProductId
    String ArtifactType = null
    ArrayList<String> Attrs

    public DeploymentItem(String artifactId, int cdaProductId, String artifactType, ArrayList<String> attrs) {
        ArtifactId = artifactId
        CDAProductId = cdaProductId
        ArtifactType = artifactType
        Attrs = attrs
    }

    public DeploymentItem(def theItem) {
        // This handles original artifactID from ePortal
        if (null != theItem.artifactID) {
            if (theItem.artifactID.getClass() == String) {
                this.ArtifactId = theItem.artifactID
            }
            // And the re-written values from this class.
        } else if (null != theItem.ArtifactId) {
            if (theItem.ArtifactId.getClass() == String) {
                this.ArtifactId = theItem.ArtifactId
            }
        } else if (null != theItem.artifactId) {
            if (theItem.artifactId.getClass() == String) {
                this.ArtifactId = theItem.artifactId
            }
        }
        // This handles original cdaProductID from ePortal
        if (null != theItem.cdaProductID) {
            if (theItem.cdaProductID.getClass() == Integer) {
                this.CDAProductId = theItem.cdaProductID
            }
            // And the re-written values from this class.
        } else if (null != theItem.CDAProductId) {
            if (theItem.CDAProductId.getClass() == Integer) {
                this.CDAProductId = theItem.CDAProductId
            }
        }

        // This handles original artifactType from ePortal
        if (null != theItem.artifactType) {
            if (theItem.artifactType.getClass() == String) {
                this.ArtifactType = theItem.artifactType
            }
            // And the re-written values from this class.
        } else if (null != theItem.ArtifactType) {
            if (theItem.ArtifactType.getClass() == String) {
                this.ArtifactType = theItem.ArtifactType
            }
        }

        if (null != theItem.attrs) {
            this.Attrs = theItem.attrs
        } else if (null != theItem.Attrs) {
            this.Attrs = theItem.Attrs
        }
        this.Attrs.removeAll(Collections.singleton(null))
        this.Attrs.removeAll(Collections.singleton(""))
    }
}
