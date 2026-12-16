using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("BuildConfigurationGroupValue")]
[Index("Group", "Value", Name = "IX_BuildConfigurationGroupValue_Composite", IsUnique = true)]
public partial class BuildConfigurationGroupValue
{
    [Key]
    public int Id { get; set; }

    public int Group { get; set; }

    public int Value { get; set; }

    [ForeignKey("Group")]
    [InverseProperty("BuildConfigurationGroupValues")]
    public virtual BuildConfigurationGroup GroupNavigation { get; set; } = null!;

    [ForeignKey("Value")]
    [InverseProperty("BuildConfigurationGroupValues")]
    public virtual BuildConfigurationValue ValueNavigation { get; set; } = null!;
}
