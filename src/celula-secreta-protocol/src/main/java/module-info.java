module br.edu.ifsp.pep.protocol {
    requires transitive com.fasterxml.jackson.databind;

    exports br.edu.ifsp.pep.protocol;

    opens br.edu.ifsp.pep.protocol to com.fasterxml.jackson.databind;
}
