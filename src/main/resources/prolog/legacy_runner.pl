:- style_check(-discontiguous).
:- use_module(library(http/json)).
:- consult('{obj_file}').
:- consult('{kb_file}').

restrictions_start_ligand(A, B) :-
    ligand(A),
    protein(B),
    A \= B.

inicio_rule(A, E, B, L) :-
    member(A, L),
    member(B, L),
    event(A, E, B),
    member(E, [association, bind]),
    restrictions_start_ligand(A, B).

final_rule(A, E, B, L) :-
    member(A, L),
    member(B, L),
    event(A, E, B),
    member(E, [association, negative_correlation, inhibit, inhibition, positive_correlation, bind, cause, stimulate, stimulation, prevent, prevention]),
    protein(A),
    protein(B),
    A \= B.

intermedios_rule(A, E, B, L) :-
    member(A, L),
    member(B, L),
    event(A, E, B),
    member(E, [association]),
    protein(A),
    protein(B),
    A \= B.

evento_especial_rule(A, E, B, L) :-
    member(A, L),
    member(B, L),
    event(A, E, B),
    member(E, [association, negative_correlation, inhibit, inhibition, positive_correlation, bind, cause, stimulate, stimulation, prevent, prevention]).

final_especial_rule(A, E, B, L) :-
    member(A, L),
    member(B, L),
    event(A, E, B),
    member(E, [association, negative_correlation, inhibit, inhibition, positive_correlation, bind, cause, stimulate, stimulation, prevent, prevention]).

dump_list(File, List) :-
    open(File, write, S, [encoding(utf8)]),
    json_write(S, List, [width(0)]),
    close(S).

run :-
    L = ['IFNA1', 'IRF1', 'IRF3', 'IRF7', 'IRF9', 'N', 'S', 'TLR2', 'TLR3', 'TLR4', 'TLR5', 'TLR7', 'TLR8', 'TLR9'],
    findall([A, E, B], inicio_rule(A, E, B, L), Inicios),
    dump_list('{inicios_file}', Inicios),
    findall([A, E, B], final_rule(A, E, B, L), Finales),
    dump_list('{finales_file}', Finales),
    findall([A, E, B], intermedios_rule(A, E, B, L), Intermedios),
    dump_list('{intermedios_file}', Intermedios),
    findall([A, E, B], evento_especial_rule(A, E, B, L), EvEsp),
    dump_list('{ev_esp_file}', EvEsp),
    findall([A, E, B], final_especial_rule(A, E, B, L), FinEsp),
    dump_list('{fin_esp_file}', FinEsp),
    halt.

:- initialization(run, main).
