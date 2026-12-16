using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[PrimaryKey("NotificationId", "ProductId")]
[Table("Subscription")]
public partial class Subscription
{
    [Key]
    public int NotificationId { get; set; }

    [Key]
    public int ProductId { get; set; }

    [StringLength(255)]
    public string Email { get; set; } = null!;

    public int CreatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime CreatedOn { get; set; }

    public int UpdatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime UpdatedOn { get; set; }

    [ForeignKey("CreatedBy")]
    [InverseProperty("SubscriptionCreatedByNavigations")]
    public virtual User CreatedByNavigation { get; set; } = null!;

    [ForeignKey("NotificationId")]
    [InverseProperty("Subscriptions")]
    public virtual Notification Notification { get; set; } = null!;

    [ForeignKey("ProductId")]
    [InverseProperty("Subscriptions")]
    public virtual Product Product { get; set; } = null!;

    [ForeignKey("UpdatedBy")]
    [InverseProperty("SubscriptionUpdatedByNavigations")]
    public virtual User UpdatedByNavigation { get; set; } = null!;
}
