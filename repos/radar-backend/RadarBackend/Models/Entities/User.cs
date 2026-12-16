using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("Username", Name = "IX_Users_Username", IsUnique = true)]
public partial class User
{
    [Key]
    public int Id { get; set; }

    [StringLength(50)]
    public string Username { get; set; } = null!;

    [StringLength(100)]
    public string? Email { get; set; }

    [StringLength(150)]
    public string? Password { get; set; }

    [StringLength(30)]
    public string? Salt { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime? CreatedOn { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime? LastLogin { get; set; }

    [Column("WWID")]
    [StringLength(8)]
    public string? Wwid { get; set; }

    [StringLength(100)]
    public string? BuildSystemLogin { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime? UpdatedOn { get; set; }

    [StringLength(256)]
    public string? CostCenter { get; set; }

    [StringLength(256)]
    public string? BusinessUnit { get; set; }

    [StringLength(256)]
    public string? BusinessGroup { get; set; }

    public bool IsServiceAccount { get; set; }

    public bool Active { get; set; }

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<BuildArtifactArtifactory> BuildArtifactArtifactories { get; set; } = new List<BuildArtifactArtifactory>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<BuildArtifactFileshare> BuildArtifactFileshares { get; set; } = new List<BuildArtifactFileshare>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<BuildConfigurationGroup> BuildConfigurationGroupCreatedByNavigations { get; set; } =
        new List<BuildConfigurationGroup>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<BuildConfigurationGroup> BuildConfigurationGroupUpdatedByNavigations { get; set; } =
        new List<BuildConfigurationGroup>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<BuildConfigurationValue> BuildConfigurationValueCreatedByNavigations { get; set; } =
        new List<BuildConfigurationValue>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<BuildConfigurationValue> BuildConfigurationValueUpdatedByNavigations { get; set; } =
        new List<BuildConfigurationValue>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<BuildNode> BuildNodeCreatedByNavigations { get; set; } = new List<BuildNode>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<BuildNode> BuildNodeUpdatedByNavigations { get; set; } = new List<BuildNode>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<BuildRecord> BuildRecordCreatedByNavigations { get; set; } = new List<BuildRecord>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<BuildRecord> BuildRecordUpdatedByNavigations { get; set; } = new List<BuildRecord>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<BuildSystem> BuildSystemCreatedByNavigations { get; set; } = new List<BuildSystem>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<BuildSystemJob> BuildSystemJobCreatedByNavigations { get; set; } = new List<BuildSystemJob>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<BuildSystemJob> BuildSystemJobUpdatedByNavigations { get; set; } = new List<BuildSystemJob>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<BuildSystem> BuildSystemUpdatedByNavigations { get; set; } = new List<BuildSystem>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<BuildSystemsMapping> BuildSystemsMappingCreatedByNavigations { get; set; } = new List<BuildSystemsMapping>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<BuildSystemsMapping> BuildSystemsMappingUpdatedByNavigations { get; set; } = new List<BuildSystemsMapping>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<Certificate> CertificateCreatedByNavigations { get; set; } = new List<Certificate>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<Certificate> CertificateUpdatedByNavigations { get; set; } = new List<Certificate>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<ComponentConfig> ComponentConfigCreatedByNavigations { get; set; } = new List<ComponentConfig>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<ComponentConfig> ComponentConfigUpdatedByNavigations { get; set; } = new List<ComponentConfig>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<Component> ComponentCreatedByNavigations { get; set; } = new List<Component>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<Component> ComponentUpdatedByNavigations { get; set; } = new List<Component>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<DockerImage> DockerImageCreatedByNavigations { get; set; } = new List<DockerImage>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<DockerImage> DockerImageUpdatedByNavigations { get; set; } = new List<DockerImage>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<Group> GroupCreatedByNavigations { get; set; } = new List<Group>();

    [InverseProperty("GrantedByNavigation")]
    public virtual ICollection<GroupPermission> GroupPermissions { get; set; } = new List<GroupPermission>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<Group> GroupUpdatedByNavigations { get; set; } = new List<Group>();

    [InverseProperty("GrantedByNavigation")]
    public virtual ICollection<GroupUser> GroupUserGrantedByNavigations { get; set; } = new List<GroupUser>();

    [InverseProperty("User")]
    public virtual ICollection<GroupUser> GroupUserUsers { get; set; } = new List<GroupUser>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<MilestoneActionConfig> MilestoneActionConfigCreatedByNavigations { get; set; } =
        new List<MilestoneActionConfig>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<MilestoneActionConfig> MilestoneActionConfigUpdatedByNavigations { get; set; } =
        new List<MilestoneActionConfig>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<Notification> NotificationCreatedByNavigations { get; set; } = new List<Notification>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<Notification> NotificationUpdatedByNavigations { get; set; } = new List<Notification>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<Product> ProductCreatedByNavigations { get; set; } = new List<Product>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<ProductGroup> ProductGroupCreatedByNavigations { get; set; } = new List<ProductGroup>();

    [InverseProperty("GrantedByNavigation")]
    public virtual ICollection<ProductGroupPermission> ProductGroupPermissions { get; set; } = new List<ProductGroupPermission>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<ProductGroup> ProductGroupUpdatedByNavigations { get; set; } = new List<ProductGroup>();

    [InverseProperty("GrantedByNavigation")]
    public virtual ICollection<ProductGroupUser> ProductGroupUserGrantedByNavigations { get; set; } = new List<ProductGroupUser>();

    [InverseProperty("User")]
    public virtual ICollection<ProductGroupUser> ProductGroupUserUsers { get; set; } = new List<ProductGroupUser>();

    [InverseProperty("ServiceAccount")]
    public virtual ICollection<Product> ProductServiceAccounts { get; set; } = new List<Product>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<Product> ProductUpdatedByNavigations { get; set; } = new List<Product>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<Server> ServerCreatedByNavigations { get; set; } = new List<Server>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<Server> ServerUpdatedByNavigations { get; set; } = new List<Server>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<SigningService> SigningServiceCreatedByNavigations { get; set; } = new List<SigningService>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<SigningService> SigningServiceUpdatedByNavigations { get; set; } = new List<SigningService>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<SigningTypeConfig> SigningTypeConfigCreatedByNavigations { get; set; } = new List<SigningTypeConfig>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<SigningTypeConfig> SigningTypeConfigUpdatedByNavigations { get; set; } = new List<SigningTypeConfig>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<SigningType> SigningTypeCreatedByNavigations { get; set; } = new List<SigningType>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<SigningType> SigningTypeUpdatedByNavigations { get; set; } = new List<SigningType>();

    [InverseProperty("CreatedByNavigation")]
    public virtual ICollection<Subscription> SubscriptionCreatedByNavigations { get; set; } = new List<Subscription>();

    [InverseProperty("UpdatedByNavigation")]
    public virtual ICollection<Subscription> SubscriptionUpdatedByNavigations { get; set; } = new List<Subscription>();

    [InverseProperty("User")]
    public virtual ICollection<Favorite> Favorites { get; set; } = new List<Favorite>();
}
