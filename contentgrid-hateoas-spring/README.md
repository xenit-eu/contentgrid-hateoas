# ContentGrid HATEOAS Spring

Extensions to [Spring HATEOAS](https://github.com/spring-projects/spring-hateoas)

 - [Affordances](#affordances)
 - [Embedded](#embedded)

## Affordances

An extension to make configuring custom affordances easier.

The two main entrypoints for this extension are:

 * [`AffordanceCustomizer#afford()`](src/main/java/com/contentgrid/hateoas/spring/affordances/AffordanceCustomizer.java)
   for creating and customizing a single `Affordance`
 * [`Affordances#of()`](src/main/java/com/contentgrid/hateoas/spring/affordances/Affordances.java) for working with multiple affordances.

### `AffordanceCustomizer`

The builtin Spring HATEOAS library only supports either creating affordances from a controller method (then it is no longer customizable),
or manually (then you have to set all parameters by hand and make sure they match an existing controller).

The `AffordanceCustomizer` provides a middle road by creating a `CustomizableAffordance` from the controller method,
allowing you to further modify it as necessary.

```java
AffordanceCustomizer.afford(methodOn(EmployeeController.class).updateEmployee(123, null))
        .configure(configurableAffordance -> configureableAffordance.withName("update"))
        .build();
```


### `Affordances`

Where `AffordanceCustomizer` allows modifying a single affordance, `Affordances` extends this for handling multiple affordances.

It provides an alternative to the Spring HATEOAS `Link` and `Affordances` API for adding affordances.

There are a couple of ways that `Affordances` can be used:

<ol>
<li>
<details>
<summary>
Using <code>#additionally()</code> to create additional affordances based on a common type.

This would mostly be used to support backwards compatibility, by exposing an affordance with the old name in addition to the affordance with a new name.
</summary>

```java
var affordances = Affordances.of(methodOn(EmployeeController.class).updateEmployee(123, null))
        .configure(configurableAffordance -> configurableAffordance.withInputMediatype(...))
        .additionally(affordanceCustomizer -> {
        // This creates a separate affordance, which also includes all settings made with `#configure()` above.
        return affordanceCustomizer.wothName("update");
        })
        // .onlyAdditional() // This avoids the base affordance being added
        .stream() // This builds the Affordance objects to add to a Link object
        .toList();

var link = linkTo(methodOn(EmployeeController.class).getEmployee(123)).withSelfRel()
        .andAffordances(affordances);
```

</details>

</li>

<li>
<details>
<summary>
Replacing the Spring HATEOAS <code>Link</code> API.

Using `#andAffordance()`/`#andAffordances()` to add additional affordance(s) that are not related to the initial affordance,
and then creating a link with all affordances using `toLink()`.
</summary>

```java
var link = Affordances.of(methodOn(EmployeeController.class).getEmployee(123))
        .andAffordance(
                afford(methodOn(EmployeeController.class).updateEmployee(123, null))
                    .configure(configurableAffordance -> configurableAffordance.withName("update"))
        )
        .toLink()
        .withSelfRel();
```

</details>
</li>

<li>
<details>
<summary>
Automatically setting up a <code>default</code> HAL-FORMS <code>_template</code>.

When using HAL-FORMS, and you only want to use custom-named affordances, you can use `#withDefault()` to automatically set
up a `_templates.default` HAL-FORMS template first, so all your named affordances are exposed as a template of their name.

Note that this only affects the HAL-FORMS mediatype and does not affect other mediatypes that support affordances.
</summary>

```java
var link = Affordances.of(methodOn(EmployeeController.class).getEmployee(123))
        .withDefault()
        .andAffordance(
           afford(methodOn(EmployeeController.class).updateEmployee(123, null))
               .configure(configurableAffordance -> configurableAffordance.withName("update"))
        )
        .toLink()
        .withSelfRel();
```

</details>
</li>

</ol>

### `CustomInputPayloadMetadata`

Modifying the `InputPayloadMetadata` for an affordance without creating a custom class for every variation.

`InputPayloadMetadata` contains a list of all properties that will be part of the affordance expected input.

For a basic case, using `ConfigurableAffordance#withInput(Class)` will suffice, but in specialized cases, it may be that
some input properties are only conditionally valid and you need to make them read-only or even hide them completely.

By using `PropertyModifier`s, these customizations can be applied in a simple way.

```java
CustomPropertyMetadata.from(EmployeeResource.class)
        .with(PropertyModifier.addSelectedValue("department", employee.getDepartment()))
        .with(PropertyModifier.drop("department").when(!allowedToModifyDepartment))
```

To use `PropertyModifier#addSelectedValue()` or `PropertyModifier#addAllowedValues()` to configure options for a property,
it is necessary to use `OptionsMetadata` in the `HalFormsConfiguration` so a mapping is properly set up.

```java
@Bean
HalFormsConfiguration halFormsConfiguration(HalConfiguration halConfiguration) {
   return new HalFormsConfiguration(halConfiguration)
           .withOptions(EmployeeResource.class, "department", new OptionsMetadata(Department.values()));
}
```

## Embedded

An extension to make it easier to manage `_embedded` data in HAL objects.

The two main entrypoints for this extension are:

* [`Embedded#in`](src/main/java/com/contentgrid/hateoas/spring/embedded/Embedded.java) for managing `_embedded` data
* [`HasEmbeddedData`](src/main/java/com/contentgrid/hateoas/spring/embedded/HasEmbeddedData.java) for automatically creating the `Embedded` object

### `Embedded`

The `Embedded` object can be used to access spring-hateoas `RepresentationModel`s that are embedded inside an other `RepresentationModel`.

When using HAL or HAL-FORMS serialization, `Embedded` also handles the serialization to the `_embedded` field.
At the same time, all the fields that are placed inside `Embedded` are automatically ignored by Jackson.

```java
class MyRootRepresentationModel extends RepresentationModel<MyRootRepresentationModel> { 
    
   private final String myOtherField;
   
   private final CollectionModel<ChildRepresentationModel> children;
   
   private final NestedRepresentationModel nested;
   
   @JsonUnwrapped // Must be unwrapped, so _embedded is placed directly on the representation model
   public Embedded getEmbeddeds() {
      return Embedded.in(this)
              .add(children) // Add a CollectionModel to the embedded
              .add(nested) // Add a single RepresentationModel subclass to the embedded
              .build();
   }
}

@Relation(collectionRelation = "xyz:child")
class ChildRepresentationModel extends RepresentationModel<ChildRepresentationModel> {
   private String id;
    
}

@Relation("xyz:nested")
class NestedRepresentationModel extends RepresentationModel<NestedRepresentationModel> {
    private String name;
    
}
```

When such an object is serialized as a HAL or HAL-FORMS response, it renders to a structure like:

```json
{
  "myOtherField": "my-value",
  "_embedded": {
     "xyz:child": [
        {
           "id": "123"
        }
     ],
     "xyz:nested": {
        "name": "nested name"
     }
  }
}
```

From the Java API, the embedded objects can be accessed as well:

```java
MyRootRepresentationModel root;
var childCollection = root.getEmbeddeds().getCollection(ChildRepresentationModel.class); // The CollectionModel<ChildRepresentationModel> (or an empty collection if it's absent)
var nestedItem = root.getEmbeddeds().getItem(NestedRepresentationModel.class); // The NestedRepresentationModel (or null if it's absent)
```

### `HasEmbeddedData`

By implementing the `HasEmbeddedData` interface, manual construction of the `Embedded` object can be avoided for most common cases.

The `Embedded` object is automatically constructed from all fields that hold a `RepresentationModel` and all methods that return a `RepresentationModel`.

Re-taking the example from above, the implementation of `getEmbeddeds()` can be removed and replaced by implementing the `HasEmbeddedData` interface.

```java
class MyRootRepresentationModel extends RepresentationModel<MyRootRepresentationModel> implements HasEmbeddedData {

   private final String myOtherField;

   private final CollectionModel<ChildRepresentationModel> children;

   private final NestedRepresentationModel nested;

}
```

> [!NOTE]
> The `HasEmbeddedData` interface makes use of reflection and to access fields and methods.
> It _only_ reads non-static fields declared in the class itself, and only calls non-static public methods that take no parameters and return a `RepresentationModel`
